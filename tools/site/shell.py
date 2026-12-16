"""Writes the shared header and footer where server/site/sell/index.php can read them. Run: python3 tools/site/shell.py"""
import pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from build import header, footer, ROOT
dest = ROOT / "server/site/private"
(dest / "shell_header.html").write_text(header("/sell/") + "\n")
(dest / "shell_header_phones.html").write_text(header("/phones/") + "\n")
(dest / "shell_footer.html").write_text(footer() + "\n")
print("ok")
