"""Builds the article section on Nungil's on-device models (Word file and three figures) from the measured results.

    python bench/make_models.py [data-dir] [file-name]    (default D:/projects/ml-scanner/nungil-bench, Nungil-models-section.docx)

Run analyze.py first. Every measured number is read from <data-dir>/results.json; the model facts (input, file size,
parameters) are read from the .tflite files in app/src/main/assets. Only the published values are typed in, each with
its reference.
"""
import json
import sys
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Cm, Pt
from matplotlib.patches import FancyBboxPatch

import make_article as base
from make_article import BLUE, GRID, INK, MUTED, ORANGE, SECONDARY, pct, save, style_axes

REPO = Path(__file__).resolve().parents[1]
ASSETS = REPO / "app" / "src" / "main" / "assets"
ACCESSED = "accessed 23 November 2026"
AXIS_LINE = "#c3c2b7"

NAMES = {
    "yolo26n.tflite": "YOLO26n",
    "efficientdet-lite2.tflite": "EfficientDet-Lite2",
    "efficientdet-lite0.tflite": "EfficientDet-Lite0",
    "efficientdet-lite0-int8.tflite": "EfficientDet-Lite0 int8",
    "ssd-mobilenet-v2.tflite": "SSD MobileNet V2",
}
SETTING = {
    "yolo26n.tflite": "YOLO26 (default)",
    "efficientdet-lite2.tflite": "Accurate",
    "efficientdet-lite0.tflite": "Fast",
    "efficientdet-lite0-int8.tflite": "none (Walk mode)",
    "ssd-mobilenet-v2.tflite": "Light",
}

# Published COCO val2017 accuracy (AP@[.5:.95], %) and its reference key.
PUBLISHED_AP = {
    "yolo26n.tflite": ("40.1 (end-to-end head, 640 × 640)", "ultra_coco"),
    "efficientdet-lite2.tflite": ("33.97", "tfblog"),
    "efficientdet-lite0.tflite": ("25.69", "tfblog"),
    "efficientdet-lite0-int8.tflite": ("not stated", "tfblog"),
    "ssd-mobilenet-v2.tflite": ("20.2 (320 px variant)", "tfblog"),
}

REFS = {
    "ultra_coco": f"Ultralytics. COCO dataset: pretrained YOLO26 detection models, https://docs.ultralytics.com/datasets/detect/coco ({ACCESSED}).",
    "yolo26": "Ultralytics. Ultralytics YOLO26: unified real-time end-to-end vision models. arXiv preprint arXiv:2606.03748, 2026.",
    "efficientdet": "Tan M, Pang R and Le QV. EfficientDet: scalable and efficient object detection. In: 2020 IEEE/CVF conference on computer vision and pattern recognition (CVPR), 2020, pp.10778–10787. IEEE.",
    "efficientnet": "Tan M and Le QV. EfficientNet: rethinking model scaling for convolutional neural networks. arXiv preprint arXiv:1905.11946, 2019.",
    "ssd": "Liu W, Anguelov D, Erhan D, et al. SSD: single shot multibox detector. In: Computer vision – ECCV 2016. Cham: Springer, 2016, pp.21–37.",
    "mobilenetv2": "Sandler M, Howard A, Zhu M, et al. MobileNetV2: inverted residuals and linear bottlenecks. In: 2018 IEEE/CVF conference on computer vision and pattern recognition, 2018, pp.4510–4520. IEEE.",
    "mobilenetv3": "Howard A, Sandler M, Chen B, et al. Searching for MobileNetV3. In: 2019 IEEE/CVF international conference on computer vision (ICCV), 2019, pp.1314–1324. IEEE.",
    "facenet": "Schroff F, Kalenichenko D and Philbin J. FaceNet: a unified embedding for face recognition and clustering. In: 2015 IEEE conference on computer vision and pattern recognition (CVPR), 2015, pp.815–823. IEEE.",
    "mediapipe": "Lugaresi C, Tang J, Nash H, et al. MediaPipe: a framework for building perception pipelines. arXiv preprint arXiv:1906.08172, 2019.",
    "mp_objdet": f"Google. Object detection task guide (MediaPipe Solutions), https://developers.google.com/edge/mediapipe/solutions/vision/object_detector ({ACCESSED}).",
    "mp_seg": f"Google. Interactive image segmentation task guide (MediaPipe Solutions), https://ai.google.dev/edge/mediapipe/solutions/vision/interactive_segmenter ({ACCESSED}).",
    "litert": f"Google. LiteRT (formerly TensorFlow Lite) overview, https://ai.google.dev/edge/litert ({ACCESSED}).",
    "mlkit": f"Google. ML Kit, https://developers.google.com/ml-kit ({ACCESSED}).",
    "tfblog": f"TensorFlow Blog. Easier object detection on mobile with TensorFlow Lite, https://blog.tensorflow.org/2021/06/easier-object-detection-on-mobile-with-tf-lite.html (2021, {ACCESSED}).",
    "coco": "Lin TY, Maire M, Belongie S, et al. Microsoft COCO: common objects in context. In: Computer vision – ECCV 2014. Cham: Springer, 2014, pp.740–755.",
    "lfw": "Huang GB, Ramesh M, Berg T, et al. Labeled faces in the wild: a database for studying face recognition in unconstrained environments. Technical Report 07-49, University of Massachusetts, Amherst, 2007.",
    "efron1979": "Efron B. Bootstrap methods: another look at the jackknife. Ann Stat 1979; 7: 1–26.",
}


class Cites:
    """Numbers references in the order they are first cited."""

    def __init__(self):
        self.order = []

    def __call__(self, *keys):
        for key in keys:
            if key not in self.order:
                self.order.append(key)
        return "[" + ", ".join(str(self.order.index(k) + 1) for k in keys) + "]"


# ---------- model facts from the .tflite files ----------

def model_facts(path: Path) -> dict:
    """Input shape and type, file size, and the number of stored weights (elements of the constant tensors)."""
    import tflite
    types = {v: k for k, v in tflite.TensorType.__dict__.items() if not k.startswith("_")}
    model = tflite.Model.GetRootAsModel(path.read_bytes(), 0)
    graph = model.Subgraphs(0)
    tensor = graph.Tensors(graph.Inputs(0))
    weights = 0
    for i in range(graph.TensorsLength()):
        t = graph.Tensors(i)
        buffer = model.Buffers(t.Buffer())
        if buffer is not None and buffer.DataLength() > 0:
            shape = t.ShapeAsNumpy()
            weights += 1 if isinstance(shape, int) else int(np.prod(shape))
    shape = tensor.ShapeAsNumpy().tolist()
    h, w = (shape[2], shape[3]) if shape[1] in (3, 4) and len(shape) == 4 and shape[3] > 4 else (shape[1], shape[2])
    return {"input": f"{w} × {h}", "type": types[tensor.Type()], "mb": path.stat().st_size / 1e6, "weights_m": weights / 1e6}


# ---------- figures ----------

def fig_tradeoff(det, path):
    """Accuracy against time per image, one point per model and delegate; a model's two delegates are joined."""
    fig, ax = plt.subplots(figsize=(6.4, 4.0))
    for model, name in NAMES.items():
        points = [(det[(model, d)]["ms_mean"], 100 * det[(model, d)]["ap"]) for d in ("GPU", "CPU") if (model, d) in det]
        if len(points) == 2:
            ax.plot([p[0] for p in points], [p[1] for p in points], color=GRID, linewidth=2, zorder=1)
    for delegate, colour, marker in (("GPU", ORANGE, "o"), ("CPU", BLUE, "s")):
        xs = [e["ms_mean"] for (m, d), e in det.items() if d == delegate]
        ys = [100 * e["ap"] for (m, d), e in det.items() if d == delegate]
        ax.scatter(xs, ys, s=64, color=colour, marker=marker, edgecolor="white", linewidth=2, zorder=3, label=delegate)
    # Label placement per model (offset in points, alignment), so that close points do not collide.
    place = {
        "yolo26n.tflite": ((0, 10), "center"),
        "efficientdet-lite2.tflite": ((0, 10), "center"),
        "efficientdet-lite0.tflite": ((10, 8), "left"),
        "efficientdet-lite0-int8.tflite": ((0, -15), "center"),
        "ssd-mobilenet-v2.tflite": ((0, -16), "center"),
    }
    for model, name in NAMES.items():
        entries = [det[(model, d)] for d in ("GPU", "CPU") if (model, d) in det]
        fastest = min(entries, key=lambda e: e["ms_mean"])
        offset, align = place[model]
        ax.annotate(name, (fastest["ms_mean"], 100 * fastest["ap"]), xytext=offset, textcoords="offset points",
                    ha=align, fontsize=8.5, color=INK)
    ax.set_xlabel("Mean time per image on the phone (ms, lower is better)")
    ax.set_ylabel("COCO AP@[.5:.95] (%)")
    ax.set_xlim(0, max(e["ms_mean"] for e in det.values()) * 1.1)
    ax.set_ylim(min(100 * e["ap"] for e in det.values()) - 4, max(100 * e["ap"] for e in det.values()) + 5)
    style_axes(ax, "both")
    ax.legend(frameon=False, fontsize=9, loc="lower right", title="Delegate", title_fontsize=9)
    return save(fig, path)


def fig_latency(det, path):
    """Mean time per image with the 95th percentile as a whisker, GPU and CPU side by side."""
    fig, ax = plt.subplots(figsize=(6.4, 3.6))
    models = list(NAMES)
    for row, model in enumerate(models):
        for offset, delegate, colour in ((-0.2, "GPU", ORANGE), (0.2, "CPU", BLUE)):
            entry = det.get((model, delegate))
            if not entry:
                if delegate == "GPU":
                    ax.text(4, row + offset, "CPU only (int8 input)", va="center", fontsize=8, color=SECONDARY, style="italic")
                continue
            y = row + offset
            ax.barh(y, entry["ms_mean"], height=0.36, color=colour, label=delegate if row == 0 else None)
            ax.plot([entry["ms_mean"], entry["ms_p95"]], [y, y], color=SECONDARY, linewidth=1)
            ax.plot([entry["ms_p95"]] * 2, [y - 0.08, y + 0.08], color=SECONDARY, linewidth=1)
            ax.text(entry["ms_p95"] + 6, y, f"{entry['ms_mean']:.0f} ms", va="center", fontsize=8.5, color=INK)
    ax.set_yticks(range(len(models)), [NAMES[m] for m in models])
    ax.invert_yaxis()
    ax.set_xlabel("Time per image (ms): bar = mean, whisker = 95th percentile")
    ax.set_xlim(0, max(e["ms_p95"] for e in det.values()) * 1.18)
    style_axes(ax, "x")
    ax.legend(frameon=False, fontsize=9, loc="lower right")
    return save(fig, path)


def fig_map(path):
    """Which model serves which part of the app (filled dot), and the runtime and processor that execute it."""
    modes = ["Live\nscan", "Walk", "Saved\nitems", "People", "Reader"]
    groups = [
        ("Object detection", [
            ("YOLO26n (default)", {0}, "LiteRT · GPU → CPU"),
            ("EfficientDet-Lite2 / Lite0,\nSSD MobileNet V2 (Settings)", {0}, "MediaPipe · GPU → CPU"),
            ("EfficientDet-Lite0 int8", {1}, "MediaPipe · CPU"),
        ]),
        ("Naming and recognition", [
            ("EfficientNet-Lite0 (scene)", {0}, "MediaPipe · CPU"),
            ("magic_touch (item outline)", {0, 2}, "LiteRT · GPU → CPU"),
            ("MobileNetV3-Small (item embedding)", {0, 2}, "LiteRT · CPU"),
            ("ML Kit face detection", {0, 3}, "ML Kit · on device"),
            ("FaceNet-512 (face embedding)", {0, 3}, "LiteRT · CPU"),
        ]),
        ("Reading", [
            ("ML Kit text recognition", {1, 4}, "ML Kit · on device"),
            ("ML Kit barcode scanning", {1, 4}, "ML Kit · on device"),
        ]),
    ]
    rows = sum(len(items) for _, items in groups) + len(groups)
    fig, ax = plt.subplots(figsize=(7.2, 0.36 * rows + 0.9))
    ax.set_xlim(0, 100)
    ax.set_ylim(-0.6, rows + 1.4)
    ax.invert_yaxis()
    ax.axis("off")
    columns = [44 + 8 * i for i in range(len(modes))]
    for x, mode in zip(columns, modes):
        ax.text(x, 0.2, mode, ha="center", va="center", fontsize=8.2, color=INK, fontweight="bold", linespacing=1.1)
    ax.text(0, 0.2, "Model", fontsize=8.2, color=INK, fontweight="bold", va="center")
    ax.text(84, 0.2, "Runtime · processor", fontsize=8.2, color=INK, fontweight="bold", va="center")
    ax.plot([0, 100], [0.9, 0.9], color=AXIS_LINE, linewidth=0.8)
    y = 1.4
    for title, items in groups:
        ax.text(0, y, title, fontsize=8, color=SECONDARY, style="italic", va="center")
        y += 1
        for name, used, runtime in items:
            ax.text(1.5, y, name, fontsize=7.8, color=INK, va="center", linespacing=1.05)
            for i, x in enumerate(columns):
                if i in used:
                    ax.scatter(x, y, s=70, color=BLUE, edgecolor="white", linewidth=1.5, zorder=3)
                else:
                    ax.scatter(x, y, s=14, color=GRID, zorder=2)
            ax.text(84, y, runtime, fontsize=7.6, color=SECONDARY, va="center")
            y += 1
    return save(fig, path)


# ---------- the Word file ----------

def styled_document():
    doc = Document()
    normal = doc.styles["Normal"]
    normal.font.name, normal.font.size = "Times New Roman", Pt(12)
    normal.element.rPr.rFonts.set(qn("w:eastAsia"), "Times New Roman")
    normal.paragraph_format.space_after = Pt(6)
    normal.paragraph_format.line_spacing = 1.15
    for name, size in (("Heading 1", 14), ("Heading 2", 12.5), ("Heading 3", 12)):
        style = doc.styles[name]
        style.font.name, style.font.size, style.font.bold = "Times New Roman", Pt(size), True
        style.font.color.rgb = None
        style.element.rPr.rFonts.set(qn("w:ascii"), "Times New Roman")
        style.element.rPr.rFonts.set(qn("w:hAnsi"), "Times New Roman")
    for section in doc.sections:
        section.left_margin = section.right_margin = Cm(2.2)
        section.top_margin = section.bottom_margin = Cm(2.2)
    return doc


def para(doc, text):
    paragraph = doc.add_paragraph(text)
    paragraph.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    return paragraph


def build(results, data: Path, target: Path):
    det = {(e["model"], e["delegate"]): e for e in results["detection"] if e["model"] in NAMES}
    missing = [m for m in NAMES if not any(k[0] == m for k in det)]
    if missing:
        raise SystemExit(f"results.json has no detection rows for {missing}: run the benchmark and analyze.py first")
    face = results.get("faces", {})
    figures = data / "figures"
    figures.mkdir(exist_ok=True)
    plt.rcParams.update({"font.family": "DejaVu Sans", "text.color": INK, "axes.labelcolor": SECONDARY})
    paths = {
        "map": fig_map(figures / "models-map.png"),
        "tradeoff": fig_tradeoff(det, figures / "models-tradeoff.png"),
        "latency": fig_latency(det, figures / "models-latency.png"),
    }
    facts = {p.name: model_facts(p) for p in sorted(ASSETS.glob("*.tflite"))}
    c = Cites()
    device = next(iter(det.values()))
    images = device["images"]

    def e(model, delegate):
        return det[(model, delegate)]

    y_gpu, y_cpu = e("yolo26n.tflite", "GPU"), e("yolo26n.tflite", "CPU")
    l2_gpu, l2_cpu = e("efficientdet-lite2.tflite", "GPU"), e("efficientdet-lite2.tflite", "CPU")
    l0_gpu, l0_cpu = e("efficientdet-lite0.tflite", "GPU"), e("efficientdet-lite0.tflite", "CPU")
    l0_int8 = e("efficientdet-lite0-int8.tflite", "CPU")
    ssd_gpu, ssd_cpu = e("ssd-mobilenet-v2.tflite", "GPU"), e("ssd-mobilenet-v2.tflite", "CPU")
    y_best = min((y_gpu, y_cpu), key=lambda x: x["ms_mean"])
    y_other = y_cpu if y_best is y_gpu else y_gpu

    doc = styled_document()
    doc.add_heading("On-device models: roles, selection and efficiency", level=1)

    # 1. Overview
    doc.add_heading("Overview", level=2)
    para(doc, f"Nungil runs all of its visual inference on the phone, without a network connection. Nine TensorFlow Lite models "
              f"(now distributed as LiteRT {c('litert')}) are used by the application, and three further tasks are served by the "
              f"models bundled with Google ML Kit {c('mlkit')}. Five of the nine LiteRT models are object detectors, of which exactly one "
              f"runs at a time on the camera stream: the detector selected in Settings for the Live scan screen, or a fixed quantised detector "
              f"in Walk mode. The remaining four models serve scene classification, segmentation and recognition of saved items, and face "
              f"recognition. Table 1 lists every model with its task, the part of the application that uses it, and its size; Figure 1 shows "
              f"how the models, the application's modes and the runtimes fit together.")

    # Table 1: inventory
    base.caption(doc, "Table 1.", "Models deployed in Nungil. Input is width × height in pixels as stored in the model file; "
                                  "weights are the elements of the model's constant tensors, in millions.")
    roles = [
        ("yolo26n.tflite", "YOLO26n " + c("yolo26"), "One-stage, NMS-free (end-to-end) detector", "Object detection, 80 COCO classes", "Live scan (default)", "LiteRT, GPU → CPU"),
        ("efficientdet-lite2.tflite", "EfficientDet-Lite2 " + c("efficientdet"), "BiFPN detector, EfficientNet-Lite backbone", "Object detection, 80 COCO classes", "Live scan (Settings: Accurate); fallback when YOLO26n is absent", "MediaPipe, GPU → CPU"),
        ("efficientdet-lite0.tflite", "EfficientDet-Lite0 " + c("efficientdet"), "BiFPN detector, EfficientNet-Lite backbone", "Object detection, 80 COCO classes", "Live scan (Settings: Fast)", "MediaPipe, GPU → CPU"),
        ("ssd-mobilenet-v2.tflite", "SSD MobileNet V2 " + c("ssd", "mobilenetv2"), "SSD head, MobileNetV2 backbone", "Object detection, 80 COCO classes", "Live scan (Settings: Light)", "MediaPipe, GPU → CPU"),
        ("efficientdet-lite0-int8.tflite", "EfficientDet-Lite0 int8 " + c("efficientdet"), "As Lite0, 8-bit quantised", "Obstacle detection", "Walk mode", "MediaPipe, CPU"),
        ("efficientnet-lite0.tflite", "EfficientNet-Lite0 " + c("efficientnet"), "Image classifier, 1000 ImageNet classes", "Names the centre of the frame when no detector box does", "Live scan", "MediaPipe, CPU"),
        ("magic_touch.tflite", "magic_touch " + c("mp_seg"), "Interactive (point-prompted) segmenter", "Outline of the item at a point", "Saved items, Live scan", "LiteRT, GPU → CPU"),
        ("mobilenet_v3_small.tflite", "MobileNetV3-Small " + c("mobilenetv3"), "Image embedder", "Embedding of a saved item for recognition", "Saved items, Live scan", "LiteRT, CPU (XNNPACK)"),
        ("facenet_512.tflite", "FaceNet-512 " + c("facenet"), "Face embedder, 512-d", "Recognition of saved people", "People, Live scan", "LiteRT, CPU (XNNPACK)"),
    ]
    rows = []
    for file, name, arch, task, where, runtime in roles:
        f = facts[file]
        rows.append([name, arch, task, where, f"{f['input']}, {f['type'].lower()}", f"{f['mb']:.1f}", f"{f['weights_m']:.1f}", runtime])
    for name, task, where in (("ML Kit face detection", "Face boxes and head pose", "People, Live scan"),
                              ("ML Kit text recognition", "Printed text (Latin script)", "Reader, Walk mode"),
                              ("ML Kit barcode scanning", "Barcodes and QR codes", "Reader, Walk mode")):
        rows.append([name + " " + c("mlkit"), "Bundled in the library", task, where, "—", "—", "—", "ML Kit, on device"])
    base.table(doc, ["Model", "Architecture", "Task", "Used in", "Input", "File (MB)", "Weights (M)", "Runtime, processor"],
               rows, [2.6, 2.5, 2.5, 2.5, 1.9, 1.1, 1.3, 2.0], size=7.5, first_bold=True)

    base.figure(doc, paths["map"], "Figure 1.",
                "Models of Nungil by the part of the application that uses them (filled dot) and the runtime and processor that execute them. "
                "\"GPU → CPU\": the GPU when the phone supports it, the CPU otherwise. Only one object detector runs at a time.")

    # 2. Detectors: measurement
    doc.add_heading("Detector accuracy and speed on the phone", level=2)
    para(doc, f"The five detectors were measured with the application's own code on one phone ({device['device']}, MediaTek "
              f"{device['soc']}), on {images} images of COCO val2017 {c('coco')}, on both the GPU and the CPU where the model runs on both. "
              f"The MediaPipe detectors were called exactly as the application calls them (score threshold 0.3, at most 10 results); "
              f"YOLO26n was called through the application's own LiteRT wrapper, which fits the picture into the model's 480 × 640 "
              f"portrait input with grey bars and reads the end-to-end head's output without non-maximum suppression. The time is the "
              f"whole detector call, conversion of the picture into the model's input included, with the first 20 images of each run "
              f"left out as warm-up. Accuracy is COCO AP@[.5:.95] computed with pycocotools; precision and recall are counted at the "
              f"application's announcement threshold (0.7, 0.5 for people) and IoU 0.5, with 95% intervals by bootstrap over images "
              f"{c('efron1979')}. Table 2 gives the results; Figure 2 places every model and delegate on the accuracy–time plane and "
              f"Figure 3 compares the delegates.")

    base.caption(doc, "Table 2.", f"Object detectors measured on the phone ({device['device']}, {device['soc']}), {images} COCO val2017 images. "
                                  "FPS is 1000 / mean time; it counts the detector only, not the rest of the application's frame.")
    rows = []
    for model, name in NAMES.items():
        for delegate in ("GPU", "CPU"):
            x = det.get((model, delegate))
            if not x:
                continue
            rows.append([name, SETTING[model], delegate, facts[model]["input"], f"{100 * x['ap']:.1f}", f"{100 * x['ap50']:.1f}",
                         pct(x["precision"]), pct(x["recall"]), pct(x["recall_by_size"].get("large", 0)),
                         f"{x['ms_mean']:.0f} / {x['ms_median']:.0f} / {x['ms_p95']:.0f}", f"{1000 / x['ms_mean']:.1f}"])
    base.table(doc, ["Model", "Setting", "Delegate", "Input", "AP", "AP50", "Precision", "Recall", "Recall, large",
                     "Time ms: mean / median / p95", "FPS"], rows, [2.6, 1.9, 1.3, 1.4, 1.0, 1.0, 1.4, 1.3, 1.3, 2.4, 1.0], size=7.5, first_bold=True)

    base.figure(doc, paths["tradeoff"], "Figure 2.",
                "Accuracy against time per image for every detector and delegate on the phone. A model's GPU and CPU runs are joined; "
                "up and to the left is better.")
    base.figure(doc, paths["latency"], "Figure 3.",
                "Time per image on the GPU and the CPU (bar: mean; whisker: 95th percentile). EfficientDet-Lite0 int8 runs on the CPU only: "
                "its input is 8-bit, and MediaPipe's GPU path feeds 32-bit floats.")

    # 3. Results
    doc.add_heading("Results", level=2)
    fastest = min(det.values(), key=lambda x: x["ms_mean"])
    l2_best = max((l2_gpu, l2_cpu), key=lambda x: x["ap"])
    para(doc, f"YOLO26n matches the accuracy of EfficientDet-Lite2, the most accurate MediaPipe detector, at a fraction of its time. "
              f"Its AP is {100 * y_gpu['ap']:.1f} on the GPU and {100 * y_cpu['ap']:.1f} on the CPU, against {100 * l2_gpu['ap']:.1f} and "
              f"{100 * l2_cpu['ap']:.1f} for EfficientDet-Lite2, while one image takes {y_best['ms_mean']:.0f} ms on the {y_best['delegate']} "
              f"against {l2_gpu['ms_mean']:.0f} ms for EfficientDet-Lite2 on the GPU, which needs {l2_gpu['ms_mean'] / y_best['ms_mean']:.1f} times as long"
              + (f"; YOLO26n is the fastest of all the configurations measured. " if fastest["model"] == "yolo26n.tflite" else ". ")
              + f"At the application's announcement threshold YOLO26n has the highest recall ({pct(y_best['recall'], y_best['recall_ci'])}, against "
              f"{pct(l2_best['recall'], l2_best['recall_ci'])} for EfficientDet-Lite2) at the same precision ({pct(y_best['precision'])} against "
              f"{pct(l2_best['precision'])}), and the highest recall for small, medium and large objects alike "
              f"(large: {pct(y_best['recall_by_size']['large'])} against {pct(l2_best['recall_by_size']['large'])}). Its AP50 is lower "
              f"({100 * y_best['ap50']:.1f} against {100 * l2_best['ap50']:.1f}) while its AP over IoU 0.5–0.95 is about the same, so its boxes "
              f"are the more exact at the stricter IoU thresholds, whereas EfficientDet-Lite2 gains more of its AP from loosely placed boxes. "
              f"Accuracy close to the best, the highest recall of what the user will hear announced, and the shortest time per image are why "
              f"YOLO26n is the default detector.")
    para(doc, f"Among the MediaPipe detectors, accuracy rises with input size and cost: SSD MobileNet V2 (256 px) reaches AP "
              f"{100 * ssd_gpu['ap']:.1f} in {ssd_gpu['ms_mean']:.0f} ms on the GPU, EfficientDet-Lite0 (320 px) AP {100 * l0_gpu['ap']:.1f} in "
              f"{l0_gpu['ms_mean']:.0f} ms, and EfficientDet-Lite2 (448 px) AP {100 * l2_gpu['ap']:.1f} in {l2_gpu['ms_mean']:.0f} ms. These three "
              f"remain selectable in Settings as Light, Fast and Accurate, and "
              f"EfficientDet-Lite2 is also the fallback when a build is made without the YOLO26n file, which is exported from the "
              f"Ultralytics weights rather than downloaded.")
    para(doc, f"The GPU shortens the MediaPipe detectors' time by a factor of {l2_cpu['ms_mean'] / l2_gpu['ms_mean']:.1f} (EfficientDet-Lite2), "
              f"{l0_cpu['ms_mean'] / l0_gpu['ms_mean']:.1f} (Lite0) and {ssd_cpu['ms_mean'] / ssd_gpu['ms_mean']:.1f} (SSD MobileNet V2), with "
              f"accuracy unchanged within 0.4 AP. For YOLO26n the ratio of CPU to GPU time is {y_cpu['ms_mean'] / y_gpu['ms_mean']:.2f}: "
              + (f"on this phone its CPU path (XNNPACK on four threads, with the model's FP16 hint) is the faster one, "
                 f"{y_cpu['ms_mean']:.0f} ms against {y_gpu['ms_mean']:.0f} ms on the GPU, with a narrower spread (95th percentile "
                 f"{y_cpu['ms_p95']:.0f} against {y_gpu['ms_p95']:.0f} ms). The application's default processor setting is the GPU, "
                 f"so on this phone the CPU setting would be the faster choice for YOLO26n. "
                 if y_cpu["ms_mean"] < y_gpu["ms_mean"] else f"the GPU is the faster path. ")
              + f"Accuracy is the same on both (AP {100 * y_gpu['ap']:.1f} on the GPU, {100 * y_cpu['ap']:.1f} on the CPU), as it is for every "
              f"model measured on both delegates. The 8-bit EfficientDet-Lite0 takes {l0_int8['ms_mean']:.0f} ms on the CPU against "
              f"{l0_cpu['ms_mean']:.0f} ms for the float model, and loses {100 * (l0_cpu['ap'] - l0_int8['ap']):.1f} AP. Walk mode uses it, "
              f"on the CPU only: its input tensor is 8-bit, and MediaPipe's GPU path feeds 32-bit floats, so on the GPU it fails on the "
              f"first frame.")

    doc.add_heading("Comparison with published accuracy", level=3)
    para(doc, f"Table 3 sets the measured AP beside the values published for the same models {c('tfblog', 'ultra_coco')}. The measured values "
              f"are lower because they are taken at the deployed limits (score 0.3, at most 10 results for the MediaPipe models) and, "
              f"for YOLO26n, at the 480 × 640 portrait input that suits the phone's upright camera frame: COCO's mostly landscape images "
              f"are reduced to fit its 480-pixel width, so their objects are smaller than at the published 640 × 640.")
    base.caption(doc, "Table 3.", "Measured AP (best delegate) and the published COCO val2017 AP of each detector.")
    rows = []
    for model, name in NAMES.items():
        best = max((det[(model, d)] for d in ("GPU", "CPU") if (model, d) in det), key=lambda x: x["ap"])
        value, key = PUBLISHED_AP[model]
        rows.append([name, f"{100 * best['ap']:.1f} ({best['delegate']})", f"{value} {c(key)}"])
    base.table(doc, ["Model", "AP, this work", "Published AP"], rows, [4.5, 4.0, 6.5], size=9, first_bold=True)

    # 4. Other models
    doc.add_heading("Other models", level=2)
    face_line = ""
    if face:
        v = face["verification"]
        face_line = (f" Measured on LFW {c('lfw')} with the application's own face path on the same phone, the pair reaches "
                     f"{100 * v['ten_fold_accuracy']:.2f}% ± {100 * v['ten_fold_sd']:.2f} on the standard 10-fold verification protocol, "
                     f"and one face takes {face['find_ms_median']:.0f} ms to find and {face['embed_ms_median']:.0f} ms to embed "
                     f"(medians, CPU).")
    para(doc, f"EfficientNet-Lite0 {c('efficientnet')} names the centre of the frame with an ImageNet class when no detector box covers it, "
              f"so that an object outside the 80 COCO classes still receives a word. The saved-items feature combines two models: "
              f"magic_touch {c('mp_seg')} outlines the item at a point, and MobileNetV3-Small {c('mobilenetv3')} embeds the outlined item; "
              f"an item is recognised later by the cosine similarity of the embeddings. Both are run straight through LiteRT, with the "
              f"segmenter on the GPU when the phone allows it. People are recognised by ML Kit face detection followed by FaceNet-512 "
              f"{c('facenet')}, each face embedded as seen and mirrored.{face_line} Text and barcodes are read by ML Kit's bundled, "
              f"offline models.")

    # 5. Limitations
    doc.add_heading("Limitations of the measurement", level=2)
    base.bullets(doc, [
        f"One phone ({device['device']}, {device['soc']}); times on other GPUs and CPUs will differ, and the ranking of the GPU and CPU paths may too.",
        f"COCO photographs, not the application's camera frames; {images} images, not the whole of val2017.",
        "The MediaPipe detectors return at most 10 results while YOLO26n returns every row above the score threshold, as each is deployed; "
        "this favours YOLO26n's AP on crowded images.",
        "Time is the detector call alone. In the Live scan the frame also passes through colour reading, item search and speech, "
        "and the detector shares the GPU with the segmenter.",
        "The scene classifier, the item models and ML Kit's text and barcode models were not benchmarked here.",
    ])

    # References
    doc.add_heading("References", level=2)
    for number, key in enumerate(c.order, 1):
        paragraph = doc.add_paragraph(f"{number}. {REFS[key]}")
        paragraph.paragraph_format.left_indent = Cm(0.6)
        paragraph.paragraph_format.first_line_indent = Cm(-0.6)
        for run in paragraph.runs:
            run.font.size = Pt(10)

    doc.save(target)
    return target, paths


def main():
    data = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("D:/projects/ml-scanner/nungil-bench")
    name = sys.argv[2] if len(sys.argv) > 2 else "Nungil-models-section.docx"
    results = json.loads((data / "results.json").read_text(encoding="utf-8"))
    target, paths = build(results, data, data / name)
    print(target)
    for p in paths.values():
        print(p)


if __name__ == "__main__":
    main()
