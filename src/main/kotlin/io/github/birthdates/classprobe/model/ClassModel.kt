package io.github.birthdates.classprobe.model

enum class Visibility(val rank: Int) {
    PUBLIC(3),
    PROTECTED(2),
    PACKAGE_PRIVATE(1),
    PRIVATE(0);

    companion object {
        fun fromAccessFlags(flags: Int): Visibility = when {
            (flags and AccessFlags.ACC_PUBLIC) != 0 -> PUBLIC
            (flags and AccessFlags.ACC_PROTECTED) != 0 -> PROTECTED
            (flags and AccessFlags.ACC_PRIVATE) != 0 -> PRIVATE
            else -> PACKAGE_PRIVATE
        }
    }
}

object AccessFlags {
    const val ACC_PUBLIC = 0x0001
    const val ACC_PRIVATE = 0x0002
    const val ACC_PROTECTED = 0x0004
    const val ACC_STATIC = 0x0008
    const val ACC_FINAL = 0x0010
    const val ACC_SUPER = 0x0020
    const val ACC_SYNCHRONIZED = 0x0020
    const val ACC_VOLATILE = 0x0040
    const val ACC_BRIDGE = 0x0040
    const val ACC_TRANSIENT = 0x0080
    const val ACC_VARARGS = 0x0080
    const val ACC_NATIVE = 0x0100
    const val ACC_INTERFACE = 0x0200
    const val ACC_ABSTRACT = 0x0400
    const val ACC_STRICT = 0x0800
    const val ACC_SYNTHETIC = 0x1000
    const val ACC_ANNOTATION = 0x2000
    const val ACC_ENUM = 0x4000
    const val ACC_MODULE = 0x8000

    fun decodeClass(flags: Int): List<String> = buildList {
        if ((flags and ACC_PUBLIC) != 0) add("public")
        if ((flags and ACC_FINAL) != 0) add("final")
        if ((flags and ACC_ABSTRACT) != 0 && (flags and ACC_INTERFACE) == 0) add("abstract")
        if ((flags and ACC_INTERFACE) != 0) add("interface")
        if ((flags and ACC_ENUM) != 0) add("enum")
        if ((flags and ACC_ANNOTATION) != 0) add("annotation")
        if ((flags and ACC_SYNTHETIC) != 0) add("synthetic")
        if ((flags and ACC_MODULE) != 0) add("module")
    }

    fun decodeMember(flags: Int, isMethod: Boolean): List<String> = buildList {
        if ((flags and ACC_PUBLIC) != 0) add("public")
        if ((flags and ACC_PROTECTED) != 0) add("protected")
        if ((flags and ACC_PRIVATE) != 0) add("private")
        if ((flags and ACC_STATIC) != 0) add("static")
        if ((flags and ACC_FINAL) != 0) add("final")
        if (isMethod && (flags and ACC_ABSTRACT) != 0) add("abstract")
        if (isMethod && (flags and ACC_SYNCHRONIZED) != 0) add("synchronized")
        if (isMethod && (flags and ACC_NATIVE) != 0) add("native")
        if (!isMethod && (flags and ACC_VOLATILE) != 0) add("volatile")
        if (!isMethod && (flags and ACC_TRANSIENT) != 0) add("transient")
        if ((flags and ACC_SYNTHETIC) != 0) add("synthetic")
    }
}

sealed interface ConstantPoolEntry {
    data object Placeholder : ConstantPoolEntry
    data class Utf8(val value: String) : ConstantPoolEntry
    data class IntegerValue(val value: Int) : ConstantPoolEntry
    data class FloatValue(val value: Float) : ConstantPoolEntry
    data class LongValue(val value: Long) : ConstantPoolEntry
    data class DoubleValue(val value: Double) : ConstantPoolEntry
    data class ClassRef(val nameIndex: Int) : ConstantPoolEntry
    data class StringRef(val stringIndex: Int) : ConstantPoolEntry
    data class FieldRef(val classIndex: Int, val nameAndTypeIndex: Int) : ConstantPoolEntry
    data class MethodRef(val classIndex: Int, val nameAndTypeIndex: Int) : ConstantPoolEntry
    data class InterfaceMethodRef(val classIndex: Int, val nameAndTypeIndex: Int) : ConstantPoolEntry
    data class NameAndType(val nameIndex: Int, val descriptorIndex: Int) : ConstantPoolEntry
    data class MethodHandle(val referenceKind: Int, val referenceIndex: Int) : ConstantPoolEntry
    data class MethodType(val descriptorIndex: Int) : ConstantPoolEntry
    data class Dynamic(val bootstrapMethodAttrIndex: Int, val nameAndTypeIndex: Int) : ConstantPoolEntry
    data class InvokeDynamic(val bootstrapMethodAttrIndex: Int, val nameAndTypeIndex: Int) : ConstantPoolEntry
    data class ModuleRef(val nameIndex: Int) : ConstantPoolEntry
    data class PackageRef(val nameIndex: Int) : ConstantPoolEntry
}

data class BytecodeInstruction(
    val offset: Int,
    val opcode: Int,
    val mnemonic: String,
    val operand: String = "",
    val comment: String = ""
)

data class ExceptionHandlerInfo(
    val startPc: Int,
    val endPc: Int,
    val handlerPc: Int,
    val catchType: String
)

data class CodeInfo(
    val maxStack: Int,
    val maxLocals: Int,
    val codeLength: Int,
    val instructions: List<BytecodeInstruction>,
    val exceptionTable: List<ExceptionHandlerInfo>
)

data class FieldInfo(
    val name: String,
    val descriptor: String,
    val readableType: String,
    val accessFlags: Int,
    val visibility: Visibility,
    val modifiers: List<String>,
    val deprecated: Boolean = false,
    val annotations: List<String> = emptyList(),
    val genericSignature: String? = null
) {
    val isStatic: Boolean get() = (accessFlags and AccessFlags.ACC_STATIC) != 0
    val isFinal: Boolean get() = (accessFlags and AccessFlags.ACC_FINAL) != 0
    val isSynthetic: Boolean get() = (accessFlags and AccessFlags.ACC_SYNTHETIC) != 0
}

data class MethodInfo(
    val name: String,
    val descriptor: String,
    val readableSignature: String,
    val returnType: String,
    val parameterTypes: List<String>,
    val accessFlags: Int,
    val visibility: Visibility,
    val modifiers: List<String>,
    val deprecated: Boolean = false,
    val annotations: List<String> = emptyList(),
    val thrownExceptions: List<String> = emptyList(),
    val genericSignature: String? = null,
    val code: CodeInfo? = null
) {
    val key: String get() = "$name$descriptor"
    val isStatic: Boolean get() = (accessFlags and AccessFlags.ACC_STATIC) != 0
    val isFinal: Boolean get() = (accessFlags and AccessFlags.ACC_FINAL) != 0
    val isAbstract: Boolean get() = (accessFlags and AccessFlags.ACC_ABSTRACT) != 0
    val isSynthetic: Boolean get() = (accessFlags and AccessFlags.ACC_SYNTHETIC) != 0
}

data class ClassSnapshot(
    val className: String,
    val simpleName: String,
    val packageName: String,
    val minorVersion: Int,
    val majorVersion: Int,
    val javaRelease: String,
    val accessFlags: Int,
    val visibility: Visibility,
    val modifiers: List<String>,
    val superClass: String?,
    val interfaces: List<String>,
    val sourceFile: String?,
    val deprecated: Boolean,
    val annotations: List<String>,
    val constantPoolSize: Int,
    val fields: List<FieldInfo>,
    val methods: List<MethodInfo>,
    val totalBytecodeSize: Int
) {
    val kind: String
        get() = when {
            (accessFlags and AccessFlags.ACC_ANNOTATION) != 0 -> "annotation"
            (accessFlags and AccessFlags.ACC_INTERFACE) != 0 -> "interface"
            (accessFlags and AccessFlags.ACC_ENUM) != 0 -> "enum"
            else -> "class"
        }
}
