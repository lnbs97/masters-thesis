from pathlib import Path
import yaml

ROOT = Path(__file__).resolve().parents[2]   # -> apps/etl/
DATA = ROOT / "data"

def load_config(path: Path | None = None) -> dict:
    with open(path or ROOT / "config" / "config.yaml") as f:
        return yaml.safe_load(f)