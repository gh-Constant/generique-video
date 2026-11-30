#!/usr/bin/env python3
"""Synthèse vocale locale en mode batch pour le projet « Générique vidéo » (étape 12).

Lit une liste de lignes (JSON), produit un WAV par ligne dans --out-dir et un manifest.json :
    [{"text": "...", "wav": "out/001.wav", "duration": 2.41}, ...]

Squelette : load_engine() et synthesize_line() sont à écrire (voir docs/12-voix-ia.md).
Usage :
    voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav \
        --lang fr --in work/lignes.json --out-dir work/
"""

from __future__ import annotations

import argparse
import json
import sys
import wave
from pathlib import Path


def fail(message: str, code: int = 1) -> None:
    """Affiche une erreur compréhensible (lue par Java) et quitte."""
    print(f"Erreur : {message}", file=sys.stderr)
    sys.exit(code)


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Synthèse vocale locale (batch) du générique.")
    parser.add_argument("--engine", choices=["xtts", "f5"], default="xtts",
                        help="modèle de clonage zero-shot à utiliser")
    parser.add_argument("--ref", required=True, type=Path,
                        help="échantillon WAV de la voix à cloner (consentement obligatoire)")
    parser.add_argument("--lang", default="fr", help="langue du texte (défaut : fr)")
    parser.add_argument("--in", dest="input", required=True, type=Path,
                        help="fichier JSON contenant une liste de chaînes")
    parser.add_argument("--out-dir", required=True, type=Path,
                        help="dossier où écrire les WAV et manifest.json")
    return parser.parse_args(argv)


def read_lines(path: Path) -> list[str]:
    """Lit le JSON d'entrée et vérifie que c'est une liste de chaînes non vides."""
    if not path.is_file():
        fail(f"fichier d'entrée introuvable : {path}")
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        fail(f"JSON invalide dans {path} : {e}")
    if not isinstance(data, list) or not all(isinstance(x, str) for x in data):
        fail("le JSON d'entrée doit être une liste de chaînes de caractères")
    lines = [x.strip() for x in data if x.strip()]
    if not lines:
        fail("aucune ligne à prononcer")
    return lines


def load_engine(engine: str, lang: str):
    """Charge le modèle UNE seule fois et le renvoie.

    Indices XTTS-v2 (paquet coqui-tts) :
        from TTS.api import TTS
        tts = TTS("tts_models/multilingual/multi-dataset/xtts_v2")
        # optionnel : tts.to("mps") ou tts.to("cpu") selon ce qui marche sur ta machine
        return tts

    Indices F5-TTS : voir la documentation du paquet f5-tts (API Python F5TTS().infer(...)).
    """
    raise NotImplementedError("TODO étape 12.2 — voir docs/12-voix-ia.md")


def synthesize_line(model, engine: str, text: str, ref: Path, lang: str, out_wav: Path) -> None:
    """Génère out_wav pour une ligne de texte avec la voix de ref.

    Indice XTTS-v2 :
        model.tts_to_file(text=text, speaker_wav=str(ref), language=lang, file_path=str(out_wav))
    """
    raise NotImplementedError("TODO étape 12.2 — voir docs/12-voix-ia.md")


def wav_duration(path: Path) -> float:
    """Durée d'un fichier WAV (PCM) en secondes, avec la bibliothèque standard."""
    with wave.open(str(path), "rb") as w:
        rate = w.getframerate()
        return w.getnframes() / float(rate) if rate else 0.0


def write_manifest(out_dir: Path, entries: list[dict]) -> Path:
    """Écrit manifest.json (liste de {"text", "wav", "duration"}) et renvoie son chemin."""
    manifest = out_dir / "manifest.json"
    manifest.write_text(json.dumps(entries, ensure_ascii=False, indent=2), encoding="utf-8")
    return manifest


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)

    if not args.ref.is_file():
        fail(f"échantillon de voix introuvable : {args.ref}")
    lines = read_lines(args.input)
    try:
        args.out_dir.mkdir(parents=True, exist_ok=True)
    except OSError as e:
        fail(f"impossible de créer le dossier de sortie {args.out_dir} : {e}")

    try:
        model = load_engine(args.engine, args.lang)
        entries = []
        for i, text in enumerate(lines, start=1):
            out_wav = args.out_dir / f"{i:03d}.wav"
            synthesize_line(model, args.engine, text, args.ref, args.lang, out_wav)
            entries.append({"text": text, "wav": str(out_wav), "duration": round(wav_duration(out_wav), 3)})
            print(f"{i}/{len(lines)} {text}", flush=True)
    except NotImplementedError as e:
        fail(f"pas encore implémenté → {e}", code=2)
    except ImportError as e:
        fail(f"bibliothèque manquante ({e}). Installer : voice/.venv/bin/pip install -r voice/requirements.txt")

    manifest = write_manifest(args.out_dir, entries)
    print(f"Manifeste écrit : {manifest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
