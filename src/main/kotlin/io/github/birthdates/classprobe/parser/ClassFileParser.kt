package io.github.birthdates.classprobe.parser

import io.github.birthdates.classprobe.model.*
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path

object ClassFileParser {

    private const val MAGIC = 0xCAFEBABE.toInt()

    fun parseFile(path: Path): ClassSnapshot = parseBytes(Files.readAllBytes(path))

    fun parseStream(input: InputStream): ClassSnapshot = parseBytes(input.readBytes())

    fun parseBytes(bytes: ByteArray): ClassSnapshot {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val magic = input.readInt()
        require(magic == MAGIC) {
            "Invalid JVM class magic: 0x${magic.toUInt().toString(16)} (expected 0xCAFEBABE)"
        }

        val minorVersion = input.readUnsignedShort()
        val majorVersion = input.readUnsignedShort()

        val cpCount = input.readUnsignedShort()
        val cp = Array<ConstantPoolEntry>(cpCount) { ConstantPoolEntry.Placeholder }
        var i = 1
        while (i < cpCount) {
            val tag = input.readUnsignedByte()
            cp[i] = when (tag) {
                1 -> ConstantPoolEntry.Utf8(input.readUTF())
                3 -> ConstantPoolEntry.IntegerValue(input.readInt())
                4 -> ConstantPoolEntry.FloatValue(input.readFloat())
                5 -> ConstantPoolEntry.LongValue(input.readLong()).also { i++ }
                6 -> ConstantPoolEntry.DoubleValue(input.readDouble()).also { i++ }
                7 -> ConstantPoolEntry.ClassRef(input.readUnsignedShort())
                8 -> ConstantPoolEntry.StringRef(input.readUnsignedShort())
                9 -> ConstantPoolEntry.FieldRef(input.readUnsignedShort(), input.readUnsignedShort())
                10 -> ConstantPoolEntry.MethodRef(input.readUnsignedShort(), input.readUnsignedShort())
                11 -> ConstantPoolEntry.InterfaceMethodRef(input.readUnsignedShort(), input.readUnsignedShort())
                12 -> ConstantPoolEntry.NameAndType(input.readUnsignedShort(), input.readUnsignedShort())
                15 -> ConstantPoolEntry.MethodHandle(input.readUnsignedByte(), input.readUnsignedShort())
                16 -> ConstantPoolEntry.MethodType(input.readUnsignedShort())
                17 -> ConstantPoolEntry.Dynamic(input.readUnsignedShort(), input.readUnsignedShort())
                18 -> ConstantPoolEntry.InvokeDynamic(input.readUnsignedShort(), input.readUnsignedShort())
                19 -> ConstantPoolEntry.ModuleRef(input.readUnsignedShort())
                20 -> ConstantPoolEntry.PackageRef(input.readUnsignedShort())
                else -> error("Unsupported constant pool tag $tag at index $i")
            }
            i++
        }

        fun utf8(index: Int): String = (cp.getOrNull(index) as? ConstantPoolEntry.Utf8)?.value ?: "#$index"

        fun className(index: Int): String {
            if (index == 0) return ""
            val ref = cp.getOrNull(index) as? ConstantPoolEntry.ClassRef ?: return "#$index"
            return DescriptorParser.internalNameToReadable(utf8(ref.nameIndex))
        }

        fun resolveCpComment(index: Int): String = when (val e = cp.getOrNull(index)) {
            is ConstantPoolEntry.Utf8 -> "\"${e.value}\""
            is ConstantPoolEntry.IntegerValue -> "int ${e.value}"
            is ConstantPoolEntry.FloatValue -> "float ${e.value}"
            is ConstantPoolEntry.LongValue -> "long ${e.value}L"
            is ConstantPoolEntry.DoubleValue -> "double ${e.value}"
            is ConstantPoolEntry.StringRef -> "\"${utf8(e.stringIndex)}\""
            is ConstantPoolEntry.ClassRef -> className(index)
            is ConstantPoolEntry.FieldRef -> {
                val nt = cp.getOrNull(e.nameAndTypeIndex) as? ConstantPoolEntry.NameAndType
                "${className(e.classIndex)}.${nt?.let { utf8(it.nameIndex) } ?: "?"}:${nt?.let { utf8(it.descriptorIndex) } ?: "?"}"
            }
            is ConstantPoolEntry.MethodRef -> {
                val nt = cp.getOrNull(e.nameAndTypeIndex) as? ConstantPoolEntry.NameAndType
                "${className(e.classIndex)}.${nt?.let { utf8(it.nameIndex) } ?: "?"}${nt?.let { utf8(it.descriptorIndex) } ?: ""}"
            }
            is ConstantPoolEntry.InterfaceMethodRef -> {
                val nt = cp.getOrNull(e.nameAndTypeIndex) as? ConstantPoolEntry.NameAndType
                "${className(e.classIndex)}.${nt?.let { utf8(it.nameIndex) } ?: "?"}${nt?.let { utf8(it.descriptorIndex) } ?: ""}"
            }
            is ConstantPoolEntry.InvokeDynamic -> {
                val nt = cp.getOrNull(e.nameAndTypeIndex) as? ConstantPoolEntry.NameAndType
                "indy:${nt?.let { utf8(it.nameIndex) } ?: "?"}${nt?.let { utf8(it.descriptorIndex) } ?: ""}"
            }
            else -> ""
        }

        fun skipBytes(count: Int) {
            var remaining = count
            while (remaining > 0) {
                val skipped = input.skipBytes(remaining)
                if (skipped <= 0) break
                remaining -= skipped
            }
        }

        fun parseAnnotations(bytes: ByteArray): List<String> {
            val ai = DataInputStream(ByteArrayInputStream(bytes))
            val num = ai.readUnsignedShort()
            val names = mutableListOf<String>()
            repeat(num) {
                val typeIdx = ai.readUnsignedShort()
                val raw = utf8(typeIdx)
                val clean = if (raw.startsWith("L") && raw.endsWith(";")) {
                    raw.substring(1, raw.length - 1).replace('/', '.')
                } else raw
                names += clean
                val numPairs = ai.readUnsignedShort()
                fun skipElementValue() {
                    val tag = ai.readUnsignedByte().toChar()
                    when (tag) {
                        'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z', 's', 'c' -> ai.readUnsignedShort()
                        'e' -> { ai.readUnsignedShort(); ai.readUnsignedShort() }
                        '@' -> {
                            ai.readUnsignedShort()
                            val n = ai.readUnsignedShort()
                            repeat(n) { ai.readUnsignedShort(); skipElementValue() }
                        }
                        '[' -> {
                            val n = ai.readUnsignedShort()
                            repeat(n) { skipElementValue() }
                        }
                    }
                }
                repeat(numPairs) { ai.readUnsignedShort(); skipElementValue() }
            }
            return names
        }

        val accessFlags = input.readUnsignedShort()
        val thisClass = className(input.readUnsignedShort())
        val superClassIdx = input.readUnsignedShort()
        val superClass = if (superClassIdx == 0) null else className(superClassIdx)

        val interfacesCount = input.readUnsignedShort()
        val interfaces = List(interfacesCount) { className(input.readUnsignedShort()) }

        // Fields
        val fieldsCount = input.readUnsignedShort()
        val fields = mutableListOf<FieldInfo>()
        repeat(fieldsCount) {
            val fFlags = input.readUnsignedShort()
            val fName = utf8(input.readUnsignedShort())
            val fDesc = utf8(input.readUnsignedShort())
            val attrsCount = input.readUnsignedShort()
            var deprecated = false
            var annotations = emptyList<String>()
            var genericSig: String? = null
            repeat(attrsCount) {
                val attrName = utf8(input.readUnsignedShort())
                val attrLen = input.readInt()
                val data = ByteArray(attrLen)
                input.readFully(data)
                when (attrName) {
                    "Deprecated" -> deprecated = true
                    "RuntimeVisibleAnnotations" -> annotations = parseAnnotations(data)
                    "Signature" -> {
                        val si = DataInputStream(ByteArrayInputStream(data))
                        genericSig = utf8(si.readUnsignedShort())
                    }
                }
            }
            fields += FieldInfo(
                name = fName,
                descriptor = fDesc,
                readableType = DescriptorParser.parseFieldDescriptor(fDesc),
                accessFlags = fFlags,
                visibility = Visibility.fromAccessFlags(fFlags),
                modifiers = AccessFlags.decodeMember(fFlags, isMethod = false),
                deprecated = deprecated,
                annotations = annotations,
                genericSignature = genericSig
            )
        }

        // Methods
        val methodsCount = input.readUnsignedShort()
        val methods = mutableListOf<MethodInfo>()
        var totalBytecodeSize = 0
        repeat(methodsCount) {
            val mFlags = input.readUnsignedShort()
            val mName = utf8(input.readUnsignedShort())
            val mDesc = utf8(input.readUnsignedShort())
            val attrsCount = input.readUnsignedShort()
            var deprecated = false
            var annotations = emptyList<String>()
            var thrownExceptions = emptyList<String>()
            var genericSig: String? = null
            var codeInfo: CodeInfo? = null

            repeat(attrsCount) {
                val attrName = utf8(input.readUnsignedShort())
                val attrLen = input.readInt()
                val data = ByteArray(attrLen)
                input.readFully(data)
                when (attrName) {
                    "Deprecated" -> deprecated = true
                    "RuntimeVisibleAnnotations" -> annotations = parseAnnotations(data)
                    "Signature" -> {
                        val si = DataInputStream(ByteArrayInputStream(data))
                        genericSig = utf8(si.readUnsignedShort())
                    }
                    "Exceptions" -> {
                        val ei = DataInputStream(ByteArrayInputStream(data))
                        val count = ei.readUnsignedShort()
                        thrownExceptions = List(count) { className(ei.readUnsignedShort()) }
                    }
                    "Code" -> {
                        val ci = DataInputStream(ByteArrayInputStream(data))
                        val maxStack = ci.readUnsignedShort()
                        val maxLocals = ci.readUnsignedShort()
                        val codeLen = ci.readInt()
                        val bytecode = ByteArray(codeLen)
                        ci.readFully(bytecode)
                        val exTableLen = ci.readUnsignedShort()
                        val exTable = List(exTableLen) {
                            val startPc = ci.readUnsignedShort()
                            val endPc = ci.readUnsignedShort()
                            val handlerPc = ci.readUnsignedShort()
                            val catchIdx = ci.readUnsignedShort()
                            ExceptionHandlerInfo(
                                startPc,
                                endPc,
                                handlerPc,
                                if (catchIdx == 0) "any" else className(catchIdx)
                            )
                        }
                        val instructions = BytecodeDisassembler.disassemble(bytecode, ::resolveCpComment)
                        totalBytecodeSize += codeLen
                        codeInfo = CodeInfo(maxStack, maxLocals, codeLen, instructions, exTable)
                    }
                }
            }

            val parsed = DescriptorParser.parseMethodDescriptor(mDesc)
            methods += MethodInfo(
                name = mName,
                descriptor = mDesc,
                readableSignature = DescriptorParser.formatMethodSignature(mName, mDesc),
                returnType = parsed.returnType,
                parameterTypes = parsed.parameterTypes,
                accessFlags = mFlags,
                visibility = Visibility.fromAccessFlags(mFlags),
                modifiers = AccessFlags.decodeMember(mFlags, isMethod = true),
                deprecated = deprecated,
                annotations = annotations,
                thrownExceptions = thrownExceptions,
                genericSignature = genericSig,
                code = codeInfo
            )
        }

        // Class attributes
        val classAttrsCount = input.readUnsignedShort()
        var sourceFile: String? = null
        var classDeprecated = false
        var classAnnotations = emptyList<String>()
        repeat(classAttrsCount) {
            val attrName = utf8(input.readUnsignedShort())
            val attrLen = input.readInt()
            when (attrName) {
                "SourceFile" -> {
                    sourceFile = utf8(input.readUnsignedShort())
                }
                "Deprecated" -> {
                    classDeprecated = true
                    skipBytes(attrLen)
                }
                "RuntimeVisibleAnnotations" -> {
                    val data = ByteArray(attrLen)
                    input.readFully(data)
                    classAnnotations = parseAnnotations(data)
                }
                else -> skipBytes(attrLen)
            }
        }

        val lastDot = thisClass.lastIndexOf('.')
        val pkg = if (lastDot >= 0) thisClass.substring(0, lastDot) else ""
        val simple = if (lastDot >= 0) thisClass.substring(lastDot + 1) else thisClass

        return ClassSnapshot(
            className = thisClass,
            simpleName = simple,
            packageName = pkg,
            minorVersion = minorVersion,
            majorVersion = majorVersion,
            javaRelease = majorVersionToRelease(majorVersion),
            accessFlags = accessFlags,
            visibility = Visibility.fromAccessFlags(accessFlags),
            modifiers = AccessFlags.decodeClass(accessFlags),
            superClass = superClass,
            interfaces = interfaces,
            sourceFile = sourceFile,
            deprecated = classDeprecated,
            annotations = classAnnotations,
            constantPoolSize = cpCount - 1,
            fields = fields,
            methods = methods,
            totalBytecodeSize = totalBytecodeSize
        )
    }

    fun majorVersionToRelease(major: Int): String = when (major) {
        49 -> "Java 5"
        50 -> "Java 6"
        51 -> "Java 7"
        52 -> "Java 8"
        53 -> "Java 9"
        54 -> "Java 10"
        55 -> "Java 11"
        56 -> "Java 12"
        57 -> "Java 13"
        58 -> "Java 14"
        59 -> "Java 15"
        60 -> "Java 16"
        61 -> "Java 17"
        62 -> "Java 18"
        63 -> "Java 19"
        64 -> "Java 20"
        65 -> "Java 21"
        66 -> "Java 22"
        67 -> "Java 23"
        else -> "JVM $major"
    }
}
