package io.github.birthdates.classprobe.diff

import io.github.birthdates.classprobe.model.ClassSnapshot
import io.github.birthdates.classprobe.model.FieldInfo
import io.github.birthdates.classprobe.model.MethodInfo
import io.github.birthdates.classprobe.model.Visibility

enum class Severity {
    BREAKING,
    WARNING,
    ADDITION,
    INFO
}

enum class SemVerBump {
    MAJOR,
    MINOR,
    PATCH,
    NONE
}

data class ApiChange(
    val id: String,
    val className: String,
    val member: String,
    val category: String,
    val severity: Severity,
    val message: String,
    val before: String = "",
    val after: String = ""
)

data class ClassDiffSummary(
    val className: String,
    val status: String,
    val breakingCount: Int,
    val warningCount: Int,
    val additionCount: Int,
    val bytecodeDelta: Int,
    val beforeBytecodeSize: Int,
    val afterBytecodeSize: Int,
    val beforeMethods: Int,
    val afterMethods: Int,
    val beforeFields: Int,
    val afterFields: Int
)

data class DiffReport(
    val baselineLabel: String,
    val targetLabel: String,
    val recommendedBump: SemVerBump,
    val compatibilityScore: Int,
    val breakingCount: Int,
    val warningCount: Int,
    val additionCount: Int,
    val infoCount: Int,
    val totalBytecodeDelta: Int,
    val totalBeforeBytecode: Int,
    val totalAfterBytecode: Int,
    val changes: List<ApiChange>,
    val classSummaries: List<ClassDiffSummary>
)

object ApiDiffEngine {

    fun diffClasses(
        before: List<ClassSnapshot>,
        after: List<ClassSnapshot>,
        baselineLabel: String = "v1",
        targetLabel: String = "v2"
    ): DiffReport {
        val beforeMap = before.associateBy { it.className }
        val afterMap = after.associateBy { it.className }
        val allNames = (beforeMap.keys + afterMap.keys).sorted()
        val changes = mutableListOf<ApiChange>()
        val summaries = mutableListOf<ClassDiffSummary>()
        var changeSeq = 1

        fun add(
            className: String,
            member: String,
            category: String,
            severity: Severity,
            message: String,
            oldVal: String = "",
            newVal: String = ""
        ) {
            changes += ApiChange(
                id = "CHG-${changeSeq.toString().padStart(3, '0')}",
                className = className,
                member = member,
                category = category,
                severity = severity,
                message = message,
                before = oldVal,
                after = newVal
            )
            changeSeq++
        }

        for (name in allNames) {
            val oldC = beforeMap[name]
            val newC = afterMap[name]

            when {
                oldC != null && newC == null -> {
                    if (oldC.visibility != Visibility.PRIVATE) {
                        add(name, "<class>", "REMOVED_CLASS", Severity.BREAKING, "Public/API class was removed.", oldC.kind, "(removed)")
                    }
                    summaries += ClassDiffSummary(
                        name, "REMOVED", 1, 0, 0,
                        -oldC.totalBytecodeSize, oldC.totalBytecodeSize, 0,
                        oldC.methods.size, 0, oldC.fields.size, 0
                    )
                }
                oldC == null && newC != null -> {
                    add(name, "<class>", "ADDED_CLASS", Severity.ADDITION, "New ${newC.kind} added to API surface.", "(none)", newC.kind)
                    summaries += ClassDiffSummary(
                        name, "ADDED", 0, 0, 1,
                        newC.totalBytecodeSize, 0, newC.totalBytecodeSize,
                        0, newC.methods.size, 0, newC.fields.size
                    )
                }
                oldC != null && newC != null -> {
                    val beforeCount = changes.size
                    compareClassHeader(oldC, newC, ::add)
                    compareFields(name, oldC.fields, newC.fields, ::add)
                    compareMethods(name, oldC.methods, newC.methods, ::add)
                    val classChanges = changes.subList(beforeCount, changes.size)
                    val b = classChanges.count { it.severity == Severity.BREAKING }
                    val w = classChanges.count { it.severity == Severity.WARNING }
                    val a = classChanges.count { it.severity == Severity.ADDITION }
                    val status = when {
                        b > 0 -> "BREAKING"
                        w > 0 -> "WARNING"
                        a > 0 -> "ENHANCED"
                        oldC.totalBytecodeSize != newC.totalBytecodeSize -> "MODIFIED"
                        else -> "UNCHANGED"
                    }
                    summaries += ClassDiffSummary(
                        name, status, b, w, a,
                        newC.totalBytecodeSize - oldC.totalBytecodeSize,
                        oldC.totalBytecodeSize, newC.totalBytecodeSize,
                        oldC.methods.size, newC.methods.size,
                        oldC.fields.size, newC.fields.size
                    )
                }
            }
        }

        val breaking = changes.count { it.severity == Severity.BREAKING }
        val warnings = changes.count { it.severity == Severity.WARNING }
        val additions = changes.count { it.severity == Severity.ADDITION }
        val info = changes.count { it.severity == Severity.INFO }

        val bump = when {
            breaking > 0 -> SemVerBump.MAJOR
            additions > 0 -> SemVerBump.MINOR
            warnings > 0 || info > 0 -> SemVerBump.PATCH
            else -> SemVerBump.NONE
        }

        val totalBeforeBc = before.sumOf { it.totalBytecodeSize }
        val totalAfterBc = after.sumOf { it.totalBytecodeSize }
        val penalty = (breaking * 14) + (warnings * 4)
        val score = (100 - penalty).coerceIn(0, 100)

        return DiffReport(
            baselineLabel = baselineLabel,
            targetLabel = targetLabel,
            recommendedBump = bump,
            compatibilityScore = score,
            breakingCount = breaking,
            warningCount = warnings,
            additionCount = additions,
            infoCount = info,
            totalBytecodeDelta = totalAfterBc - totalBeforeBc,
            totalBeforeBytecode = totalBeforeBc,
            totalAfterBytecode = totalAfterBc,
            changes = changes,
            classSummaries = summaries
        )
    }

    private fun compareClassHeader(
        oldC: ClassSnapshot,
        newC: ClassSnapshot,
        add: (String, String, String, Severity, String, String, String) -> Unit
    ) {
        val name = oldC.className
        if (newC.visibility.rank < oldC.visibility.rank) {
            add(name, "<class>", "VISIBILITY_NARROWED", Severity.BREAKING, "Class visibility was narrowed.", oldC.visibility.name, newC.visibility.name)
        }
        if (oldC.superClass != newC.superClass) {
            add(name, "<class>", "SUPERCLASS_CHANGED", Severity.BREAKING, "Superclass hierarchy changed.", oldC.superClass ?: "none", newC.superClass ?: "none")
        }
        val removedIfaces = oldC.interfaces - newC.interfaces.toSet()
        for (iface in removedIfaces) {
            add(name, "<class>", "INTERFACE_REMOVED", Severity.BREAKING, "Removed implemented interface.", iface, "(removed)")
        }
        val addedIfaces = newC.interfaces - oldC.interfaces.toSet()
        for (iface in addedIfaces) {
            add(name, "<class>", "INTERFACE_ADDED", Severity.ADDITION, "Added implemented interface.", "(none)", iface)
        }
        if (!oldC.deprecated && newC.deprecated) {
            add(name, "<class>", "CLASS_DEPRECATED", Severity.WARNING, "Class is now marked @Deprecated.", "active", "@Deprecated")
        }
        if (oldC.majorVersion != newC.majorVersion) {
            val sev = if (newC.majorVersion > oldC.majorVersion) Severity.WARNING else Severity.INFO
            add(name, "<bytecode>", "TARGET_JVM_CHANGED", sev, "Compiled bytecode target version changed.", oldC.javaRelease, newC.javaRelease)
        }
    }

    private fun compareFields(
        className: String,
        oldFields: List<FieldInfo>,
        newFields: List<FieldInfo>,
        add: (String, String, String, Severity, String, String, String) -> Unit
    ) {
        val oldMap = oldFields.filterNot { it.isSynthetic || it.visibility == Visibility.PRIVATE }.associateBy { it.name }
        val newMap = newFields.filterNot { it.isSynthetic || it.visibility == Visibility.PRIVATE }.associateBy { it.name }
        for (name in (oldMap.keys + newMap.keys).sorted()) {
            val o = oldMap[name]
            val n = newMap[name]
            when {
                o != null && n == null ->
                    add(className, name, "REMOVED_FIELD", Severity.BREAKING, "Public/protected field was removed.", o.readableType, "(removed)")
                o == null && n != null ->
                    add(className, name, "ADDED_FIELD", Severity.ADDITION, "New field added.", "(none)", n.readableType)
                o != null && n != null -> {
                    if (o.descriptor != n.descriptor) {
                        add(className, name, "FIELD_TYPE_CHANGED", Severity.BREAKING, "Field binary type changed.", o.readableType, n.readableType)
                    }
                    if (n.visibility.rank < o.visibility.rank) {
                        add(className, name, "FIELD_VISIBILITY_NARROWED", Severity.BREAKING, "Field visibility was narrowed.", o.visibility.name, n.visibility.name)
                    }
                    if (!o.isFinal && n.isFinal) {
                        add(className, name, "FIELD_BECAME_FINAL", Severity.BREAKING, "Mutable field became final.", "mutable", "final")
                    }
                    if (o.isStatic != n.isStatic) {
                        add(className, name, "FIELD_STATIC_CHANGED", Severity.BREAKING, "Field static modifier changed.", "static=${o.isStatic}", "static=${n.isStatic}")
                    }
                    if (!o.deprecated && n.deprecated) {
                        add(className, name, "FIELD_DEPRECATED", Severity.WARNING, "Field is now marked @Deprecated.", "active", "@Deprecated")
                    }
                }
            }
        }
    }

    private fun compareMethods(
        className: String,
        oldMethods: List<MethodInfo>,
        newMethods: List<MethodInfo>,
        add: (String, String, String, Severity, String, String, String) -> Unit
    ) {
        val oldMap = oldMethods.filterNot { it.isSynthetic || it.visibility == Visibility.PRIVATE }.associateBy { it.key }
        val newMap = newMethods.filterNot { it.isSynthetic || it.visibility == Visibility.PRIVATE }.associateBy { it.key }
        for (key in (oldMap.keys + newMap.keys).sorted()) {
            val o = oldMap[key]
            val n = newMap[key]
            when {
                o != null && n == null ->
                    add(className, o.readableSignature, "REMOVED_METHOD", Severity.BREAKING, "Method descriptor no longer exists in binary API.", o.readableSignature, "(removed)")
                o == null && n != null -> {
                    if (n.isAbstract) {
                        add(className, n.readableSignature, "ADDED_ABSTRACT_METHOD", Severity.BREAKING, "New abstract method breaks existing subclasses/implementors.", "(none)", n.readableSignature)
                    } else {
                        add(className, n.readableSignature, "ADDED_METHOD", Severity.ADDITION, "New method added to API.", "(none)", n.readableSignature)
                    }
                }
                o != null && n != null -> {
                    if (n.visibility.rank < o.visibility.rank) {
                        add(className, o.readableSignature, "METHOD_VISIBILITY_NARROWED", Severity.BREAKING, "Method visibility narrowed.", o.visibility.name, n.visibility.name)
                    }
                    if (!o.isFinal && n.isFinal) {
                        add(className, o.readableSignature, "METHOD_BECAME_FINAL", Severity.BREAKING, "Overridable method became final.", "overridable", "final")
                    }
                    if (o.isStatic != n.isStatic) {
                        add(className, o.readableSignature, "METHOD_STATIC_CHANGED", Severity.BREAKING, "Method static modifier changed.", "static=${o.isStatic}", "static=${n.isStatic}")
                    }
                    if (!o.deprecated && n.deprecated) {
                        add(className, o.readableSignature, "METHOD_DEPRECATED", Severity.WARNING, "Method is now marked @Deprecated.", "active", "@Deprecated")
                    }
                    val oldLen = o.code?.codeLength ?: 0
                    val newLen = n.code?.codeLength ?: 0
                    val delta = newLen - oldLen
                    if (delta != 0) {
                        add(className, o.readableSignature, "BYTECODE_SIZE_CHANGED", Severity.INFO, "Method bytecode size changed by ${if (delta > 0) "+$delta" else "$delta"} bytes.", "$oldLen B", "$newLen B")
                    }
                }
            }
        }
    }
}
