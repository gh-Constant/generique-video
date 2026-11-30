#!/usr/bin/env python3
"""Synthèse vocale locale en mode batch pour le projet « Générique vidéo » (étape 12).

Lit une liste de lignes (JSON), produit un WAV par ligne dans --out-dir et un manifest.json :
    [{"text": "...", "wav": "out/001.wav", "duration": 2.41}, ...]

Moteurs :
    xtts  XTTS-v2 (paquet coqui-tts) : clonage zero-shot multilingue, français inclus ;
    f5    F5-TTS (paquet f5-tts) : clonage zero-shot (le modèle de base est surtout anglais/chinois) ;
    test  bips sinusoïdaux, bibliothèque standard uniquement : sert à tester le dialogue Java <-> Python
          sans télécharger de modèle (utilisé par les tests JUnit).
Usage :
    voice/.venv/bin/python voice/speak.py --engine xtts --ref voice/refs/moi.wav \
        --lang fr --in work/lignes.json --out-dir work/
"""

from __future__ import annotations

import argparse
import json
import math
import struct
import sys
import wave
from pathlib import Path


def fail(message: str, code: int = 1) -> None:
    """Affiche une erreur compréhensible (lue par Java) et quitte."""
    print(f"Erreur : {message}", file=sys.stderr)
    sys.exit(code)


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Synthèse vocale locale (batch) du générique.")
    parser.add_argument("--engine", choices=["xtts", "f5", "test"], default="xtts",
                        help="modèle de clonage zero-shot à utiliser (test = bips, sans modèle)")
    parser.add_argument("--ref", type=Path,
                        help="échantillon WAV de la voix à cloner (consentement obligatoire ; inutile pour test)")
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
    """Charge le modèle UNE seule fois (plusieurs secondes) et le renvoie.

    Les imports sont faits ICI et pas en haut du fichier : le moteur « test » doit marcher sans torch installé.
    """
    if engine == "test":
        return None
    if engine == "xtts":
        import torch
        from TTS.api import TTS
        # Apple Silicon : XTTS ne marche pas bien sur « mps » ; le CPU est fiable (≈ 1 à 3 s par ligne).
        device = "cuda" if torch.cuda.is_available() else "cpu"
        return TTS("tts_models/multilingual/multi-dataset/xtts_v2").to(device)
    if engine == "f5":
        from f5_tts.api import F5TTS
        return F5TTS()
    fail(f"moteur inconnu : {engine}")


def synthesize_line(model, engine: str, text: str, ref: Path | None, lang: str, out_wav: Path) -> None:
    """Génère out_wav (WAV PCM 16 bits mono) pour une ligne de texte avec la voix de ref.

    On écrit TOUJOURS du PCM 16 bits : c'est ce que Java (javax.sound) sait lire pour mesurer la durée.
    """
    if engine == "test":
        write_beep(text, out_wav)
        return
    import soundfile as sf
    if engine == "xtts":
        # tts() renvoie la liste des échantillons (float entre -1 et 1) ; on choisit nous-mêmes le format d'écriture.
        samples = model.tts(text=text, speaker_wav=str(ref), language=lang)
        rate = model.synthesizer.output_sample_rate  # 24 000 Hz pour XTTS-v2
        sf.write(str(out_wav), samples, rate, subtype="PCM_16")
    elif engine == "f5":
        # ref_text="" : F5 transcrit lui-même l'échantillon (Whisper) pour aligner voix et texte.
        samples, rate, _ = model.infer(ref_file=str(ref), ref_text="", gen_text=text)
        sf.write(str(out_wav), samples, rate, subtype="PCM_16")


def write_beep(text: str, out_wav: Path, rate: int = 22050) -> None:
    """Moteur « test » : un bip dont la durée dépend de la longueur du texte (0,05 s par caractère, 0,3 à 3 s).

    Assez pour vérifier toute la chaîne (durées, planification, mixage) de façon reproductible.
    """
    duration = min(3.0, max(0.3, 0.05 * len(text)))
    n = int(duration * rate)
    frames = bytearray()
    for i in range(n):
        # Sinus à 660 Hz, amplitude 0,3, avec 10 ms de fondu au début et à la fin (sinon « clic »).
        envelope = min(1.0, i / (0.01 * rate), (n - i) / (0.01 * rate))
        value = int(32767 * 0.3 * envelope * math.sin(2 * math.pi * 660 * i / rate))
        frames += struct.pack("<h", value)  # entier 16 bits signé, little-endian = PCM 16 bits
    with wave.open(str(out_wav), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(bytes(frames))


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

    if args.engine != "test" and (args.ref is None or not args.ref.is_file()):
        fail(f"échantillon de voix introuvable : {args.ref} (option --ref obligatoire pour cloner une voix)")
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
    except ImportError as e:
        fail(f"bibliothèque manquante ({e}). Installer : voice/.venv/bin/pip install -r voice/requirements.txt")

    manifest = write_manifest(args.out_dir, entries)
    print(f"Manifeste écrit : {manifest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
