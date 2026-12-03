#!/usr/bin/env python3
"""Patch the vendored dirtyFrag CMake file in CI only.

The upstream directory name contains parentheses. Linux ninja invokes the
compiler through /bin/sh, so unquoted CMake flags break with `Syntax error:
"(" unexpected`. Keep upstream sources pristine in git; apply the quoting
workarounds to the CI checkout before building.
"""
from pathlib import Path

path = Path(
    "upstream/Pro(众测开放中)/src/PermissionManager/app/src/main/cpp/"
    "dirtyFrag/CMakeLists.txt"
)
text = path.read_text(encoding="utf-8")

if "    VERBATIM\n)" not in text:
    text = text.replace(
        '    COMMENT "Building splicehelper"\n)',
        '    COMMENT "Building splicehelper"\n    VERBATIM\n)',
    )

text = text.replace(
    '${CMAKE_ASM_FLAGS} -I${JNI_DIR}',
    '${CMAKE_ASM_FLAGS} -I\\"${JNI_DIR}\\"',
)
text = text.replace(
    '${CMAKE_C_FLAGS} -I${JNI_DIR}',
    '${CMAKE_C_FLAGS} -I\\"${JNI_DIR}\\"',
)

path.write_text(text, encoding="utf-8")
print(f"patched {path}")
