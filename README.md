# classprobe

[![CI](https://github.com/birthdates/classprobe/actions/workflows/ci.yml/badge.svg)](https://github.com/birthdates/classprobe/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.0-7F52FF.svg)](https://kotlinlang.org)
[![JVM](https://img.shields.io/badge/JVM-21%2B-orange.svg)](https://adoptium.net)

**classprobe** is a hyper-niche JVM bytecode parser, binary compatibility diff engine, and interactive web studio written in pure Kotlin.

Inspect compiled `.class` binaries directly from raw bytes (JVMS §4), disassemble bytecode instructions with resolved constant pool symbols, detect binary-breaking API changes (JVMS §5 / JLS §13), and automatically compute SemVer bump recommendations in CI or locally.

---

## Preview

![classprobe Overview & SemVer Studio](docs/preview-overview.png)

![classprobe Bytecode Disassembler](docs/preview-bytecode.png)

---

## Features

- **Pure Kotlin `.class` Binary Parser (JVMS §4)**
  - Magic number validation (`0xCAFEBABE`), major/minor version → Java release mapping (Java 5–23).
  - Full constant pool parser (`Utf8`, `Integer`, `Float`, `Long`, `Double`, `Class`, `String`, `FieldRef`, `MethodRef`, `InterfaceMethodRef`, `NameAndType`, `MethodHandle`, `MethodType`, `Dynamic`, `InvokeDynamic`, `Module`, `Package`).
  - Decodes access flags, superclass hierarchy, interfaces, fields, methods, `Code`, `Signature`, `Exceptions`, `Deprecated`, `RuntimeVisibleAnnotations`, and `SourceFile` attributes.
- **JVM Descriptor & Signature Formatter**
  - Converts raw descriptors like `(Ljava/util/List;I[B)Z` into readable signatures (`boolean validate(java.util.List, int, byte[])`).
- **Bytecode Disassembler**
  - Decodes JVM opcodes with PC offsets, hex opcodes, mnemonics, operands, and resolved constant pool symbolic comments.
- **Binary Compatibility & SemVer Diff Engine**
  - Detects `REMOVED_CLASS`, `ADDED_CLASS`, `VISIBILITY_NARROWED`, `SUPERCLASS_CHANGED`, `INTERFACE_REMOVED`, `ADDED_ABSTRACT_METHOD`, `REMOVED_METHOD`, `METHOD_BECAME_FINAL`, `METHOD_STATIC_CHANGED`, `FIELD_TYPE_CHANGED`, `FIELD_BECAME_FINAL`, `TARGET_JVM_CHANGED`, deprecations, and bytecode size deltas.
  - Calculates compatibility score (`0–100`), recommended SemVer bump (`MAJOR`, `MINOR`, `PATCH`, `NONE`), and per-class impact breakdown.
- **Interactive Local Web Studio**
  - Built-in lightweight HTTP server (zero external runtime dependencies) with 4 views:
    - **Overview & SemVer Report** (KPI cards, severity chart, class breakdown, filterable change log)
    - **API Diff Explorer** (searchable before/after signature diffs)
    - **Bytecode Disassembler** (inspect real parsed `.class` files, including `classprobe`'s own compiled bytecode)
    - **Inspect `.class` File** (upload any local `.class` file for instant parsing)
- **CI-Ready CLI**
  - `--json` output and `--fail-on-breaking` exit code gate.

---

## Quick Start

```bash
# Run the interactive Web Studio with built-in demo snapshots
make demo
# Open http://localhost:8484
```

Or run directly with Gradle:

```bash
# Launch the Web Studio
gradle run --args="serve --port 8484 --demo"

# Run the demo diff in CLI mode
gradle run --args="diff --demo"

# Emit machine-readable JSON
gradle run --args="diff --demo --json"

# Compare two real compiled .class files and fail CI on breaking changes
gradle run --args="diff path/to/OldApi.class path/to/NewApi.class --fail-on-breaking"

# Inspect a single .class file as JSON
gradle run --args="inspect path/to/MyClass.class"
```

---

## Running Tests & Build

```bash
make test
make build
```

---

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
