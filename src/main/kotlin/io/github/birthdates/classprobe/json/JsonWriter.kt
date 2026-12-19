package io.github.birthdates.classprobe.json

import io.github.birthdates.classprobe.diff.ApiChange
import io.github.birthdates.classprobe.diff.ClassDiffSummary
import io.github.birthdates.classprobe.diff.DiffReport
import io.github.birthdates.classprobe.model.*

object JsonWriter {

    fun escape(value: String): String = buildString(value.length + 4) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun q(value: String): String = "\"${escape(value)}\""

    fun writeReport(report: DiffReport): String = buildString {
        append("{")
        append("\"baselineLabel\":").append(q(report.baselineLabel)).append(",")
        append("\"targetLabel\":").append(q(report.targetLabel)).append(",")
        append("\"recommendedBump\":").append(q(report.recommendedBump.name)).append(",")
        append("\"compatibilityScore\":").append(report.compatibilityScore).append(",")
        append("\"breakingCount\":").append(report.breakingCount).append(",")
        append("\"warningCount\":").append(report.warningCount).append(",")
        append("\"additionCount\":").append(report.additionCount).append(",")
        append("\"infoCount\":").append(report.infoCount).append(",")
        append("\"totalBytecodeDelta\":").append(report.totalBytecodeDelta).append(",")
        append("\"totalBeforeBytecode\":").append(report.totalBeforeBytecode).append(",")
        append("\"totalAfterBytecode\":").append(report.totalAfterBytecode).append(",")
        append("\"changes\":[").append(report.changes.joinToString(",") { writeChange(it) }).append("],")
        append("\"classSummaries\":[").append(report.classSummaries.joinToString(",") { writeSummary(it) }).append("]")
        append("}")
    }

    private fun writeChange(c: ApiChange): String =
        "{\"id\":${q(c.id)},\"className\":${q(c.className)},\"member\":${q(c.member)}," +
            "\"category\":${q(c.category)},\"severity\":${q(c.severity.name)}," +
            "\"message\":${q(c.message)},\"before\":${q(c.before)},\"after\":${q(c.after)}}"

    private fun writeSummary(s: ClassDiffSummary): String =
        "{\"className\":${q(s.className)},\"status\":${q(s.status)}," +
            "\"breakingCount\":${s.breakingCount},\"warningCount\":${s.warningCount}," +
            "\"additionCount\":${s.additionCount},\"bytecodeDelta\":${s.bytecodeDelta}," +
            "\"beforeBytecodeSize\":${s.beforeBytecodeSize},\"afterBytecodeSize\":${s.afterBytecodeSize}," +
            "\"beforeMethods\":${s.beforeMethods},\"afterMethods\":${s.afterMethods}," +
            "\"beforeFields\":${s.beforeFields},\"afterFields\":${s.afterFields}}"

    fun writeClassSnapshot(c: ClassSnapshot, includeInstructions: Boolean = true): String = buildString {
        append("{")
        append("\"className\":").append(q(c.className)).append(",")
        append("\"simpleName\":").append(q(c.simpleName)).append(",")
        append("\"packageName\":").append(q(c.packageName)).append(",")
        append("\"kind\":").append(q(c.kind)).append(",")
        append("\"minorVersion\":").append(c.minorVersion).append(",")
        append("\"majorVersion\":").append(c.majorVersion).append(",")
        append("\"javaRelease\":").append(q(c.javaRelease)).append(",")
        append("\"visibility\":").append(q(c.visibility.name)).append(",")
        append("\"modifiers\":[").append(c.modifiers.joinToString(",") { q(it) }).append("],")
        append("\"superClass\":").append(c.superClass?.let(::q) ?: "null").append(",")
        append("\"interfaces\":[").append(c.interfaces.joinToString(",") { q(it) }).append("],")
        append("\"sourceFile\":").append(c.sourceFile?.let(::q) ?: "null").append(",")
        append("\"deprecated\":").append(c.deprecated).append(",")
        append("\"annotations\":[").append(c.annotations.joinToString(",") { q(it) }).append("],")
        append("\"constantPoolSize\":").append(c.constantPoolSize).append(",")
        append("\"totalBytecodeSize\":").append(c.totalBytecodeSize).append(",")
        append("\"fields\":[").append(c.fields.joinToString(",") { writeField(it) }).append("],")
        append("\"methods\":[").append(c.methods.joinToString(",") { writeMethod(it, includeInstructions) }).append("]")
        append("}")
    }

    private fun writeField(f: FieldInfo): String =
        "{\"name\":${q(f.name)},\"descriptor\":${q(f.descriptor)},\"readableType\":${q(f.readableType)}," +
            "\"visibility\":${q(f.visibility.name)},\"modifiers\":[${f.modifiers.joinToString(",") { q(it) }}]," +
            "\"deprecated\":${f.deprecated}}"

    private fun writeMethod(m: MethodInfo, includeInstructions: Boolean): String = buildString {
        append("{")
        append("\"name\":").append(q(m.name)).append(",")
        append("\"descriptor\":").append(q(m.descriptor)).append(",")
        append("\"readableSignature\":").append(q(m.readableSignature)).append(",")
        append("\"returnType\":").append(q(m.returnType)).append(",")
        append("\"visibility\":").append(q(m.visibility.name)).append(",")
        append("\"modifiers\":[").append(m.modifiers.joinToString(",") { q(it) }).append("],")
        append("\"deprecated\":").append(m.deprecated).append(",")
        if (m.code != null) {
            append("\"code\":{")
            append("\"maxStack\":").append(m.code.maxStack).append(",")
            append("\"maxLocals\":").append(m.code.maxLocals).append(",")
            append("\"codeLength\":").append(m.code.codeLength).append(",")
            if (includeInstructions) {
                append("\"instructions\":[")
                append(m.code.instructions.joinToString(",") { ins ->
                    "{\"offset\":${ins.offset},\"opcode\":${ins.opcode},\"mnemonic\":${q(ins.mnemonic)}," +
                        "\"operand\":${q(ins.operand)},\"comment\":${q(ins.comment)}}"
                })
                append("]")
            } else {
                append("\"instructions\":[]")
            }
            append("}")
        } else {
            append("\"code\":null")
        }
        append("}")
    }
}
