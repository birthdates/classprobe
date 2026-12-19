package io.github.birthdates.classprobe

import io.github.birthdates.classprobe.demo.DemoFixtures
import io.github.birthdates.classprobe.diff.ApiDiffEngine
import io.github.birthdates.classprobe.diff.SemVerBump
import io.github.birthdates.classprobe.diff.Severity
import io.github.birthdates.classprobe.json.JsonWriter
import io.github.birthdates.classprobe.parser.BytecodeDisassembler
import io.github.birthdates.classprobe.parser.ClassFileParser
import io.github.birthdates.classprobe.parser.DescriptorParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ClassProbeTest {

    @Test
    fun `parses primitive and array field descriptors`() {
        assertEquals("int", DescriptorParser.parseFieldDescriptor("I"))
        assertEquals("long[]", DescriptorParser.parseFieldDescriptor("[J"))
        assertEquals("java.lang.String[][]", DescriptorParser.parseFieldDescriptor("[[Ljava/lang/String;"))
    }

    @Test
    fun `parses method descriptors and formats signature`() {
        val parsed = DescriptorParser.parseMethodDescriptor("(Ljava/util/List;I[B)Z")
        assertEquals(listOf("java.util.List", "int", "byte[]"), parsed.parameterTypes)
        assertEquals("boolean", parsed.returnType)
        assertEquals(
            "boolean validate(java.util.List, int, byte[])",
            DescriptorParser.formatMethodSignature("validate", "(Ljava/util/List;I[B)Z")
        )
    }

    @Test
    fun `parses real compiled class file bytes`() {
        val snap = DemoFixtures.loadRealSelfSnapshot()
        assertEquals("io.github.birthdates.classprobe.parser.DescriptorParser", snap.className)
        assertTrue(snap.constantPoolSize > 20)
        assertTrue(snap.methods.isNotEmpty())
        assertTrue(snap.totalBytecodeSize > 0)
        assertTrue(snap.majorVersion >= 52)
    }

    @Test
    fun `rejects invalid class magic bytes`() {
        val ex = assertThrows(IllegalArgumentException::class.java) {
            ClassFileParser.parseBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03))
        }
        assertTrue(ex.message!!.contains("Invalid JVM class magic"))
    }

    @Test
    fun `disassembles bytecode instructions with resolved symbols`() {
        val code = byteArrayOf(
            0x2A,             // aload_0
            0xB4.toByte(), 0x00, 0x07, // getfield #7
            0xB0.toByte()     // areturn
        )
        val ins = BytecodeDisassembler.disassemble(code) { idx -> "Foo.bar:Ljava/lang/String; (#$idx)" }
        assertEquals(3, ins.size)
        assertEquals("aload_0", ins[0].mnemonic)
        assertEquals("getfield", ins[1].mnemonic)
        assertEquals("#7", ins[1].operand)
        assertTrue(ins[1].comment.contains("Foo.bar"))
        assertEquals("areturn", ins[2].mnemonic)
    }

    @Test
    fun `detects breaking changes and recommends MAJOR bump`() {
        val report = DemoFixtures.loadDemoReport()
        assertEquals(SemVerBump.MAJOR, report.recommendedBump)
        assertTrue(report.breakingCount >= 5)
        assertTrue(report.additionCount >= 3)
        assertTrue(report.warningCount >= 1)
        assertTrue(report.compatibilityScore in 0..99)
        assertTrue(report.changes.any { it.category == "ADDED_ABSTRACT_METHOD" && it.severity == Severity.BREAKING })
        assertTrue(report.changes.any { it.category == "REMOVED_CLASS" && it.severity == Severity.BREAKING })
        assertTrue(report.changes.any { it.category == "FIELD_TYPE_CHANGED" && it.severity == Severity.BREAKING })
    }

    @Test
    fun `identical snapshots produce NONE bump and score 100`() {
        val v1 = DemoFixtures.baselineV1()
        val report = ApiDiffEngine.diffClasses(v1, v1, "v1", "v1")
        assertEquals(SemVerBump.NONE, report.recommendedBump)
        assertEquals(100, report.compatibilityScore)
        assertEquals(0, report.breakingCount)
        assertEquals(0, report.totalBytecodeDelta)
    }

    @Test
    fun `serializes report to valid JSON shape`() {
        val json = JsonWriter.writeReport(DemoFixtures.loadDemoReport())
        assertTrue(json.startsWith("{") && json.endsWith("}"))
        assertTrue(json.contains("\"recommendedBump\":\"MAJOR\""))
        assertTrue(json.contains("\"changes\":["))
        assertTrue(json.contains("\"classSummaries\":["))
    }
}
