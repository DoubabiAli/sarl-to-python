import ast
import sys
from pathlib import Path


def check_generated(filename):
    try:
        source = Path(filename).read_text(encoding="utf-8")

        ast.parse(source, filename=filename)

        print(f"[OK] {filename}: valid Python syntax")
        return True

    except SyntaxError as error:
        print(f"[ERROR] {filename}: invalid Python syntax")
        print(f"Line: {error.lineno}")
        print(f"Column: {error.offset}")
        print(f"Message: {error.msg}")
        return False

    except (OSError, UnicodeError) as error:
        print(f"[ERROR] {error}")
        return False


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: python runtime/check_generated.py <file.py>")
        sys.exit(1)

    success = True

    for filename in sys.argv[1:]:
        if not check_generated(filename):
            success = False

    sys.exit(0 if success else 1)