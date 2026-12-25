"""Build five standalone Windows GUI executables from already generated deltas."""
import argparse
from pathlib import Path
import shutil
import subprocess
import sys


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("payloads", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--release", default="0.4.1")
    parser.add_argument("--family", action="append", choices=("Photon", "Complementary", "Mellow", "Sundial", "Complementary-Euphoria", "Complementary-Reimagined-Euphoria"),
                        help="Build only the selected family. May be supplied more than once.")
    args = parser.parse_args()
    tools = Path(__file__).resolve().parent
    staging = Path.cwd() / "build/patcher-exes"
    for family in args.family or ("Photon", "Complementary", "Complementary-Euphoria", "Mellow", "Sundial"):
        stage = staging / family
        stage.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(args.payloads / (family + ".json.gz"), stage / "payload.json.gz")
        subprocess.run([sys.executable, "-m", "PyInstaller", "--noconfirm", "--clean", "--onefile",
                        "--windowed", "--noupx", "--name", f"{family}-SLO-Patcher-{args.release}",
                        "--distpath", str(args.output.resolve()), "--workpath", str(stage / "work"),
                        "--specpath", str(stage), "--add-data", str(stage / "payload.json.gz") + ";.",
                        str(tools / "app.py")], check=True)


if __name__ == "__main__":
    main()
