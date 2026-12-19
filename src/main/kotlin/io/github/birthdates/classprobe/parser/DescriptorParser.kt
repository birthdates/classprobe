package io.github.birthdates.classprobe.parser

object DescriptorParser {

    data class ParsedMethodDescriptor(
        val parameterTypes: List<String>,
        val returnType: String
    )

    fun parseFieldDescriptor(descriptor: String): String {
        val (type, _) = parseSingleType(descriptor, 0)
        return type
    }

    fun parseMethodDescriptor(descriptor: String): ParsedMethodDescriptor {
        require(descriptor.startsWith('(')) { "Invalid method descriptor: $descriptor" }
        var idx = 1
        val params = mutableListOf<String>()
        while (idx < descriptor.length && descriptor[idx] != ')') {
            val (type, nextIdx) = parseSingleType(descriptor, idx)
            params.add(type)
            idx = nextIdx
        }
        require(idx < descriptor.length && descriptor[idx] == ')') {
            "Unclosed parameter list in descriptor: $descriptor"
        }
        val (retType, _) = parseSingleType(descriptor, idx + 1)
        return ParsedMethodDescriptor(params, retType)
    }

    fun formatMethodSignature(name: String, descriptor: String): String {
        val parsed = parseMethodDescriptor(descriptor)
        return "${parsed.returnType} $name(${parsed.parameterTypes.joinToString(", ")})"
    }

    fun internalNameToReadable(internalName: String): String =
        internalName.replace('/', '.')

    fun shortTypeName(fullType: String): String {
        val clean = fullType.trim()
        val arraySuffix = if (clean.endsWith("[]")) {
            val count = generateSequence(clean) { if (it.endsWith("[]")) it.dropLast(2) else null }
                .count() - 1
            "[]".repeat(count)
        } else ""
        val base = clean.removeSuffix(arraySuffix)
        return base.substringAfterLast('.') + arraySuffix
    }

    private fun parseSingleType(descriptor: String, start: Int): Pair<String, Int> {
        var idx = start
        var arrayDims = 0
        while (idx < descriptor.length && descriptor[idx] == '[') {
            arrayDims++
            idx++
        }
        require(idx < descriptor.length) { "Truncated descriptor: $descriptor" }
        val base = when (descriptor[idx]) {
            'B' -> "byte".also { idx++ }
            'C' -> "char".also { idx++ }
            'D' -> "double".also { idx++ }
            'F' -> "float".also { idx++ }
            'I' -> "int".also { idx++ }
            'J' -> "long".also { idx++ }
            'S' -> "short".also { idx++ }
            'Z' -> "boolean".also { idx++ }
            'V' -> "void".also { idx++ }
            'L' -> {
                val semi = descriptor.indexOf(';', idx + 1)
                require(semi > idx) { "Unterminated object descriptor: $descriptor" }
                val className = descriptor.substring(idx + 1, semi).replace('/', '.')
                idx = semi + 1
                className
            }
            else -> error("Unknown descriptor char '${descriptor[idx]}' in $descriptor")
        }
        return (base + "[]".repeat(arrayDims)) to idx
    }
}
