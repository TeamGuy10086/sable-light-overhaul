"""Adapter for the fingerprinted Reimagined r5.9.3 + Euphoria Patches 1.10.5 source."""
import argparse
import importlib.util
from pathlib import Path

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--powershell", default="pwsh")
    args = parser.parse_args()
    path = Path(__file__).with_name("apply-complementary-current.py")
    spec = importlib.util.spec_from_file_location("complementary_adapter", path)
    adapter = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(adapter)
    adapter.build(args.source, args.output, args.powershell, reimagined_euphoria=True)
    print(args.output.resolve())

if __name__ == "__main__":
    main()
