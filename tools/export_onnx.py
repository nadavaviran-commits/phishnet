#!/usr/bin/env python3
"""
Phase 4 — Export the trained AlephBERT v2 phishing classifier to a quantized
ONNX model for on-device inference, and emit the tokenizer vocab + a parity
fixture so the Kotlin tokenizer can be validated against the Python reference.

Outputs (into ./build_model/):
  - model_fp32.onnx        full-precision export (intermediate)
  - model_int8.onnx        INT8 dynamic-quantized model  -> bundled into the app
  - vocab.txt              WordPiece vocab (from onlplab/alephbert-base)
  - parity.json            sample texts -> {input_ids, logits, label} reference
"""
import json
import os
import re

import torch
from transformers import AutoTokenizer, AutoModelForSequenceClassification

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
MODEL_SRC = os.path.join(ROOT, "model_src")
OUT = os.path.join(ROOT, "build_model")
os.makedirs(OUT, exist_ok=True)

TOKENIZER_NAME = "onlplab/alephbert-base"
MAX_LEN = 128
ID2LABEL = {0: "תקין (legit)", 1: "פישינג (phishing)"}


def clean_text(text: str) -> str:
    """EXACT replica of the notebook's preprocessing."""
    text = re.sub(r"https?://\S+", "[LINK]", text)
    return " ".join(text.split())


def main():
    print("Loading tokenizer:", TOKENIZER_NAME)
    tokenizer = AutoTokenizer.from_pretrained(TOKENIZER_NAME)
    print("Loading model from:", MODEL_SRC)
    model = AutoModelForSequenceClassification.from_pretrained(MODEL_SRC)
    model.eval()

    # --- Export vocab.txt (WordPiece vocab) ---
    vocab_path = os.path.join(OUT, "vocab.txt")
    # save_vocabulary writes vocab.txt for BERT WordPiece tokenizers
    tokenizer.save_vocabulary(OUT)
    assert os.path.exists(vocab_path), "vocab.txt not written"
    print("Wrote", vocab_path)

    # --- ONNX export (fp32) ---
    dummy = tokenizer(
        "שלום עולם", return_tensors="pt", padding="max_length",
        truncation=True, max_length=MAX_LEN,
    )
    fp32 = os.path.join(OUT, "model_fp32.onnx")
    torch.onnx.export(
        model,
        (dummy["input_ids"], dummy["attention_mask"], dummy["token_type_ids"]),
        fp32,
        input_names=["input_ids", "attention_mask", "token_type_ids"],
        output_names=["logits"],
        dynamic_axes={
            "input_ids": {0: "batch", 1: "seq"},
            "attention_mask": {0: "batch", 1: "seq"},
            "token_type_ids": {0: "batch", 1: "seq"},
            "logits": {0: "batch"},
        },
        opset_version=17,
        do_constant_folding=True,
    )
    print("Wrote", fp32, f"({os.path.getsize(fp32)//(1024*1024)} MB)")

    # --- INT8 dynamic quantization ---
    from onnxruntime.quantization import quantize_dynamic, QuantType
    int8 = os.path.join(OUT, "model_int8.onnx")
    quantize_dynamic(fp32, int8, weight_type=QuantType.QInt8)
    print("Wrote", int8, f"({os.path.getsize(int8)//(1024*1024)} MB)")

    # --- Parity fixture: run fp32 torch + int8 onnx on curated + nb samples ---
    import onnxruntime as ort
    sess = ort.InferenceSession(int8, providers=["CPUExecutionProvider"])

    samples = [
        # curated demo set
        "קוד האימות שלך הוא 847293. תוקף הקוד 5 דקות. לאומי",
        "הבן שלך מאושפז — צריך אישור חשבון הבנק שלך כדי לשלם את הביטוח. לחץ כאן מייד: http://bit.ly/3xF9kz",
        "יקר לקוח, חבילה שלך ממתינה במחסן. תשלום נדרש של 4.90 ש\"ח. נא לשלם מייד כדי לקבל את המשלוח: http://israel-post.delivery.xyz/pay",
        # notebook fixtures (with explicit tags)
        "[BANK] חשבונך הוקפא. אשר פרטים: [LINK]",
        "שלום משה, חבילתך הגיעה לסניף.",
    ]

    fixture = []
    for raw in samples:
        cleaned = clean_text(raw)
        enc = tokenizer(
            cleaned, return_tensors="np", padding="max_length",
            truncation=True, max_length=MAX_LEN,
        )
        ids = enc["input_ids"].astype("int64")
        mask = enc["attention_mask"].astype("int64")
        types = enc["token_type_ids"].astype("int64")

        # torch fp32 reference
        with torch.no_grad():
            tlogits = model(
                input_ids=torch.tensor(ids),
                attention_mask=torch.tensor(mask),
                token_type_ids=torch.tensor(types),
            ).logits[0].tolist()

        # onnx int8
        ologits = sess.run(
            ["logits"],
            {"input_ids": ids, "attention_mask": mask, "token_type_ids": types},
        )[0][0].tolist()

        # non-padded token ids for Kotlin parity check
        n = int(mask.sum())
        nonpad_ids = ids[0][:n].tolist()
        label = int(max(range(len(ologits)), key=lambda i: ologits[i]))

        fixture.append({
            "raw": raw,
            "cleaned": cleaned,
            "input_ids_nonpad": nonpad_ids,
            "torch_logits": tlogits,
            "onnx_int8_logits": ologits,
            "onnx_label": label,
            "onnx_label_name": ID2LABEL[label],
        })
        print(f"\n{raw[:50]!r}")
        print(f"  ids[:{n}] = {nonpad_ids}")
        print(f"  torch logits = {tlogits}")
        print(f"  int8  logits = {ologits}")
        print(f"  -> {ID2LABEL[label]}")

    with open(os.path.join(OUT, "parity.json"), "w", encoding="utf-8") as f:
        json.dump(fixture, f, ensure_ascii=False, indent=2)
    print("\nWrote", os.path.join(OUT, "parity.json"))


if __name__ == "__main__":
    main()
