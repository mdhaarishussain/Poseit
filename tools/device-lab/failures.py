"""Prints every failed test with the first lines of its reason (Gradle's quiet log leaves them out)."""
import glob
import xml.etree.ElementTree as ET

ran = failed = 0
for path in glob.glob("*/build/test-results/*/*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        ran += 1
        for bad in case.findall("failure") + case.findall("error"):
            failed += 1
            lines = (bad.text or bad.get("message") or "").splitlines()
            own = [l for l in lines if "com.poseit" in l][:4]
            print(f"FAILED {case.get('classname')} > {case.get('name')}")
            print("   | " + "\n   | ".join((lines[:3] + own)), flush=True)
print(f"{ran} tests, {failed} failed")
