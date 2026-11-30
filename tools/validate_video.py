#!/usr/bin/env python3
"""Validate a DualCam Enhanced recording with ffprobe and ffmpeg."""
import argparse
import json
import subprocess
import sys


def run(*args):
    return subprocess.run(args, capture_output=True, text=True, check=False)


def number(value, default=0.0):
    try:
        return float(value)
    except (TypeError, ValueError):
        return default


def validate(path):
    errors = []
    probe = run("ffprobe", "-v", "error", "-show_format", "-show_streams",
                "-show_packets", "-of", "json", path)
    if probe.returncode:
        return ["ffprobe failed: " + probe.stderr.strip()]
    data = json.loads(probe.stdout)
    streams = data.get("streams", [])
    video = next((s for s in streams if s.get("codec_type") == "video"), None)
    audio = next((s for s in streams if s.get("codec_type") == "audio"), None)
    if not video or video.get("codec_name") != "h264":
        errors.append("video must be H.264")
    if not audio or audio.get("codec_name") != "aac" or audio.get("profile") != "LC":
        errors.append("audio must be AAC-LC")
    if video:
        if (video.get("width"), video.get("height")) not in ((1080, 1920), (1920, 1080), (720, 1280), (1280, 720), (2160, 3840), (3840, 2160)):
            errors.append("unexpected resolution")
        if video.get("pix_fmt") not in ("yuv420p", "nv12"):
            errors.append("video is not 8-bit YUV 4:2:0")
        if video.get("color_transfer") in ("smpte2084", "arib-std-b67"):
            errors.append("HDR transfer function detected")
        if video.get("color_space") not in (None, "unknown", "bt709"):
            errors.append("video is not BT.709")
    fmt = data.get("format", {})
    if "mp4" not in fmt.get("format_name", ""):
        errors.append("container is not MP4")
    duration = number(fmt.get("duration"))
    if not 0.05 <= duration <= 24 * 3600:
        errors.append(f"implausible duration: {duration}s")
    packets = data.get("packets", [])
    starts = {}
    ends = {}
    for stream in (video, audio):
        if not stream:
            continue
        index = stream["index"]
        track = [p for p in packets if p.get("stream_index") == index]
        if not track:
            errors.append(f"stream {index} has no packets")
            continue
        pts = [number(p.get("pts_time"), -1) for p in track]
        # AAC encoder priming and H.264 B-frame reordering may start slightly negative.
        if any(p < -0.1 for p in pts):
            errors.append(f"stream {index} has invalid PTS")
        if stream is audio and any(b <= a for a, b in zip(pts, pts[1:])):
            errors.append("audio PTS is not increasing")
        # B-frames may reorder video PTS; DTS must remain monotonic.
        dts = [number(p.get("dts_time"), -1) for p in track]
        if any(b <= a for a, b in zip(dts, dts[1:])):
            errors.append(f"stream {index} DTS is not increasing")
        starts[index] = min(pts)
        ends[index] = max(pts) + number(track[-1].get("duration_time"))
        if abs(starts[index]) > 0.5:
            errors.append(f"stream {index} starts at {starts[index]:.3f}s")
        if video is stream:
            frames = int(stream.get("nb_frames") or len(track))
            if frames < 2 or ends[index] <= starts[index]:
                errors.append("video has too few or invalid frames")
            if duration > 0 and frames / duration < 2:
                errors.append("MP4 duration is disproportionate to frame count")
    if video and audio and video["index"] in starts and audio["index"] in starts:
        if abs(starts[video["index"]] - starts[audio["index"]]) > 0.5:
            errors.append("audio/video start offset exceeds 500 ms")
        if abs(ends[video["index"]] - ends[audio["index"]]) > 1.0:
            errors.append("audio/video end offset exceeds 1 second")
    if video and video["index"] in ends and abs(duration - ends[video["index"]]) > 1.0:
        errors.append("MP4 duration differs from video packet duration by over 1 second")
    decoded = run("ffmpeg", "-v", "error", "-xerror", "-i", path, "-map", "0:v:0",
                  "-map", "0:a:0", "-f", "null", "-")
    if decoded.returncode:
        errors.append("full FFmpeg decode failed: " + decoded.stderr.strip()[-500:])
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("video")
    args = parser.parse_args()
    failures = validate(args.video)
    print("FAIL: " + "; ".join(failures) if failures else "PASS: MP4 tracks, timing and decode")
    sys.exit(bool(failures))
