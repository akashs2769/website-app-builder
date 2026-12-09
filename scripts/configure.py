import os
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.parse import urlsplit

url = os.environ["SITE_URL"]
name = os.environ["APP_NAME"]
package = os.environ["PACKAGE_ID"]
version = os.environ["VERSION_NAME"]
code = os.environ["VERSION_CODE"]
third_party_cookies = os.environ.get("THIRD_PARTY_COOKIES", "false")

parsed = urlsplit(url)
if (parsed.scheme != "https" or not parsed.hostname or parsed.username is not None
        or parsed.password is not None or "\\" in url
        or any(c.isspace() or ord(c) < 32 or ord(c) == 127 for c in url)):
    raise ValueError("HTTPS URL required")
# Accessing port validates numeric syntax and range.
parsed.port
if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", package):
    raise ValueError("Invalid package ID")
if not re.fullmatch(r"[0-9]+(\.[0-9]+){1,3}", version):
    raise ValueError("Invalid version name")
if not re.fullmatch(r"[0-9]{1,10}", code) or not 1 <= int(code) <= 2100000000:
    raise ValueError("Invalid version code")
if not name.strip() or len(name) > 60 or any(ord(c) < 32 for c in name):
    raise ValueError("Invalid app name")
if third_party_cookies not in {"true", "false"}:
    raise ValueError("Invalid third-party cookie policy")

values = Path("app/src/main/res/values")
strings = ET.Element("resources")
for key, value in [("app_name", name), ("website_url", url)]:
    escaped = value.replace("\\", "\\\\").replace('"', '\\"')
    ET.SubElement(strings, "string", name=key, formatted="false").text = f'"{escaped}"'
ET.ElementTree(strings).write(values / "strings.xml", encoding="utf-8")

webview = ET.Element("resources")
ET.SubElement(webview, "bool", name="third_party_cookies").text = third_party_cookies
ET.ElementTree(webview).write(values / "webview.xml", encoding="utf-8")

gradle = Path("app/build.gradle")
config = gradle.read_text()
config = re.sub(r"(?m)^\s*applicationId '[^']*'", f"  applicationId '{package}'", config)
config = re.sub(r"(?m)^\s*versionName '[^']*'", f"  versionName '{version}'", config)
config = re.sub(r"(?m)^\s*versionCode [0-9]+", f"  versionCode {int(code)}", config)
gradle.write_text(config)
