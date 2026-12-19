package io.github.birthdates.classprobe.parser

import io.github.birthdates.classprobe.model.BytecodeInstruction

object BytecodeDisassembler {

    fun disassemble(
        code: ByteArray,
        resolveCp: (Int) -> String
    ): List<BytecodeInstruction> {
        val out = mutableListOf<BytecodeInstruction>()
        var pc = 0

        fun u1(offset: Int): Int = code[offset].toInt() and 0xFF
        fun s1(offset: Int): Int = code[offset].toInt()
        fun u2(offset: Int): Int = (u1(offset) shl 8) or u1(offset + 1)
        fun s2(offset: Int): Int = ((code[offset].toInt() shl 8) or u1(offset + 1)).toShort().toInt()
        fun s4(offset: Int): Int =
            (u1(offset) shl 24) or (u1(offset + 1) shl 16) or (u1(offset + 2) shl 8) or u1(offset + 3)

        while (pc < code.size) {
            val startPc = pc
            val op = u1(pc++)
            when (op) {
                0x00 -> out += BytecodeInstruction(startPc, op, "nop")
                0x01 -> out += BytecodeInstruction(startPc, op, "aconst_null")
                0x02 -> out += BytecodeInstruction(startPc, op, "iconst_m1")
                in 0x03..0x08 -> out += BytecodeInstruction(startPc, op, "iconst_${op - 3}")
                0x09 -> out += BytecodeInstruction(startPc, op, "lconst_0")
                0x0A -> out += BytecodeInstruction(startPc, op, "lconst_1")
                0x0B -> out += BytecodeInstruction(startPc, op, "fconst_0")
                0x0C -> out += BytecodeInstruction(startPc, op, "fconst_1")
                0x0D -> out += BytecodeInstruction(startPc, op, "fconst_2")
                0x0E -> out += BytecodeInstruction(startPc, op, "dconst_0")
                0x0F -> out += BytecodeInstruction(startPc, op, "dconst_1")
                0x10 -> {
                    val v = s1(pc++)
                    out += BytecodeInstruction(startPc, op, "bipush", v.toString())
                }
                0x11 -> {
                    val v = s2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "sipush", v.toString())
                }
                0x12 -> {
                    val idx = u1(pc++)
                    out += BytecodeInstruction(startPc, op, "ldc", "#$idx", resolveCp(idx))
                }
                0x13 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "ldc_w", "#$idx", resolveCp(idx))
                }
                0x14 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "ldc2_w", "#$idx", resolveCp(idx))
                }
                0x15 -> out += BytecodeInstruction(startPc, op, "iload", u1(pc++).toString())
                0x16 -> out += BytecodeInstruction(startPc, op, "lload", u1(pc++).toString())
                0x17 -> out += BytecodeInstruction(startPc, op, "fload", u1(pc++).toString())
                0x18 -> out += BytecodeInstruction(startPc, op, "dload", u1(pc++).toString())
                0x19 -> out += BytecodeInstruction(startPc, op, "aload", u1(pc++).toString())
                in 0x1A..0x1D -> out += BytecodeInstruction(startPc, op, "iload_${op - 0x1A}")
                in 0x1E..0x21 -> out += BytecodeInstruction(startPc, op, "lload_${op - 0x1E}")
                in 0x22..0x25 -> out += BytecodeInstruction(startPc, op, "fload_${op - 0x22}")
                in 0x26..0x29 -> out += BytecodeInstruction(startPc, op, "dload_${op - 0x26}")
                in 0x2A..0x2D -> out += BytecodeInstruction(startPc, op, "aload_${op - 0x2A}")
                0x2E -> out += BytecodeInstruction(startPc, op, "iaload")
                0x32 -> out += BytecodeInstruction(startPc, op, "aaload")
                0x36 -> out += BytecodeInstruction(startPc, op, "istore", u1(pc++).toString())
                0x37 -> out += BytecodeInstruction(startPc, op, "lstore", u1(pc++).toString())
                0x3A -> out += BytecodeInstruction(startPc, op, "astore", u1(pc++).toString())
                in 0x3B..0x3E -> out += BytecodeInstruction(startPc, op, "istore_${op - 0x3B}")
                in 0x3F..0x42 -> out += BytecodeInstruction(startPc, op, "lstore_${op - 0x3F}")
                in 0x4B..0x4E -> out += BytecodeInstruction(startPc, op, "astore_${op - 0x4B}")
                0x53 -> out += BytecodeInstruction(startPc, op, "aastore")
                0x57 -> out += BytecodeInstruction(startPc, op, "pop")
                0x58 -> out += BytecodeInstruction(startPc, op, "pop2")
                0x59 -> out += BytecodeInstruction(startPc, op, "dup")
                0x5A -> out += BytecodeInstruction(startPc, op, "dup_x1")
                0x5F -> out += BytecodeInstruction(startPc, op, "swap")
                0x60 -> out += BytecodeInstruction(startPc, op, "iadd")
                0x61 -> out += BytecodeInstruction(startPc, op, "ladd")
                0x64 -> out += BytecodeInstruction(startPc, op, "isub")
                0x68 -> out += BytecodeInstruction(startPc, op, "imul")
                0x6C -> out += BytecodeInstruction(startPc, op, "idiv")
                0x70 -> out += BytecodeInstruction(startPc, op, "irem")
                0x84 -> {
                    val idx = u1(pc++)
                    val inc = s1(pc++)
                    out += BytecodeInstruction(startPc, op, "iinc", "$idx, $inc")
                }
                0x99 -> out += branch(startPc, op, "ifeq", s2(pc)).also { pc += 2 }
                0x9A -> out += branch(startPc, op, "ifne", s2(pc)).also { pc += 2 }
                0x9B -> out += branch(startPc, op, "iflt", s2(pc)).also { pc += 2 }
                0x9C -> out += branch(startPc, op, "ifge", s2(pc)).also { pc += 2 }
                0x9D -> out += branch(startPc, op, "ifgt", s2(pc)).also { pc += 2 }
                0x9E -> out += branch(startPc, op, "ifle", s2(pc)).also { pc += 2 }
                0x9F -> out += branch(startPc, op, "if_icmpeq", s2(pc)).also { pc += 2 }
                0xA0 -> out += branch(startPc, op, "if_icmpne", s2(pc)).also { pc += 2 }
                0xA1 -> out += branch(startPc, op, "if_icmplt", s2(pc)).also { pc += 2 }
                0xA2 -> out += branch(startPc, op, "if_icmpge", s2(pc)).also { pc += 2 }
                0xA3 -> out += branch(startPc, op, "if_icmpgt", s2(pc)).also { pc += 2 }
                0xA4 -> out += branch(startPc, op, "if_icmple", s2(pc)).also { pc += 2 }
                0xA5 -> out += branch(startPc, op, "if_acmpeq", s2(pc)).also { pc += 2 }
                0xA6 -> out += branch(startPc, op, "if_acmpne", s2(pc)).also { pc += 2 }
                0xA7 -> out += branch(startPc, op, "goto", s2(pc)).also { pc += 2 }
                0xAC -> out += BytecodeInstruction(startPc, op, "ireturn")
                0xAD -> out += BytecodeInstruction(startPc, op, "lreturn")
                0xAE -> out += BytecodeInstruction(startPc, op, "freturn")
                0xAF -> out += BytecodeInstruction(startPc, op, "dreturn")
                0xB0 -> out += BytecodeInstruction(startPc, op, "areturn")
                0xB1 -> out += BytecodeInstruction(startPc, op, "return")
                0xB2 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "getstatic", "#$idx", resolveCp(idx))
                }
                0xB3 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "putstatic", "#$idx", resolveCp(idx))
                }
                0xB4 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "getfield", "#$idx", resolveCp(idx))
                }
                0xB5 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "putfield", "#$idx", resolveCp(idx))
                }
                0xB6 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "invokevirtual", "#$idx", resolveCp(idx))
                }
                0xB7 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "invokespecial", "#$idx", resolveCp(idx))
                }
                0xB8 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "invokestatic", "#$idx", resolveCp(idx))
                }
                0xB9 -> {
                    val idx = u2(pc); val count = u1(pc + 2); pc += 4
                    out += BytecodeInstruction(startPc, op, "invokeinterface", "#$idx, $count", resolveCp(idx))
                }
                0xBA -> {
                    val idx = u2(pc); pc += 4
                    out += BytecodeInstruction(startPc, op, "invokedynamic", "#$idx", resolveCp(idx))
                }
                0xBB -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "new", "#$idx", resolveCp(idx))
                }
                0xBC -> {
                    val atype = u1(pc++)
                    val typeName = when (atype) {
                        4 -> "boolean"; 5 -> "char"; 6 -> "float"; 7 -> "double"
                        8 -> "byte"; 9 -> "short"; 10 -> "int"; 11 -> "long"
                        else -> "type($atype)"
                    }
                    out += BytecodeInstruction(startPc, op, "newarray", typeName)
                }
                0xBD -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "anewarray", "#$idx", resolveCp(idx))
                }
                0xBE -> out += BytecodeInstruction(startPc, op, "arraylength")
                0xBF -> out += BytecodeInstruction(startPc, op, "athrow")
                0xC0 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "checkcast", "#$idx", resolveCp(idx))
                }
                0xC1 -> {
                    val idx = u2(pc); pc += 2
                    out += BytecodeInstruction(startPc, op, "instanceof", "#$idx", resolveCp(idx))
                }
                0xC6 -> out += branch(startPc, op, "ifnull", s2(pc)).also { pc += 2 }
                0xC7 -> out += branch(startPc, op, "ifnonnull", s2(pc)).also { pc += 2 }
                0xC8 -> {
                    val off = s4(pc); pc += 4
                    out += BytecodeInstruction(startPc, op, "goto_w", (startPc + off).toString())
                }
                0xAA -> {
                    val pad = (4 - (pc % 4)) % 4
                    pc += pad
                    val defaultOff = s4(pc); pc += 4
                    val low = s4(pc); pc += 4
                    val high = s4(pc); pc += 4
                    val count = (high - low + 1).coerceAtLeast(0)
                    pc += count * 4
                    out += BytecodeInstruction(startPc, op, "tableswitch", "$low..$high", "default=${startPc + defaultOff}")
                }
                0xAB -> {
                    val pad = (4 - (pc % 4)) % 4
                    pc += pad
                    val defaultOff = s4(pc); pc += 4
                    val nPairs = s4(pc).coerceAtLeast(0); pc += 4
                    pc += nPairs * 8
                    out += BytecodeInstruction(startPc, op, "lookupswitch", "$nPairs pairs", "default=${startPc + defaultOff}")
                }
                else -> {
                    out += BytecodeInstruction(startPc, op, "op_0x${op.toString(16).padStart(2, '0')}")
                }
            }
        }
        return out
    }

    private fun branch(startPc: Int, op: Int, mnemonic: String, relativeOffset: Int): BytecodeInstruction =
        BytecodeInstruction(startPc, op, mnemonic, (startPc + relativeOffset).toString())
}
