package io.github.birthdates.classprobe.demo

import io.github.birthdates.classprobe.diff.ApiDiffEngine
import io.github.birthdates.classprobe.diff.DiffReport
import io.github.birthdates.classprobe.model.*
import io.github.birthdates.classprobe.parser.ClassFileParser

object DemoFixtures {

    fun loadDemoReport(): DiffReport =
        ApiDiffEngine.diffClasses(
            before = baselineV1(),
            after = targetV2(),
            baselineLabel = "payment-sdk-1.4.2.jar",
            targetLabel = "payment-sdk-2.0.0-rc1.jar"
        )

    fun loadRealSelfSnapshot(): ClassSnapshot {
        val classPath = "/io/github/birthdates/classprobe/parser/DescriptorParser.class"
        val stream = DemoFixtures::class.java.getResourceAsStream(classPath)
            ?: error("Could not locate own class bytes: $classPath")
        return stream.use { ClassFileParser.parseStream(it) }
    }

    fun loadDemoClasses(): List<ClassSnapshot> = listOf(
        loadRealSelfSnapshot(),
        targetV2().first(),
        targetV2()[1]
    )

    private fun method(
        name: String,
        desc: String,
        ret: String,
        params: List<String>,
        flags: Int = AccessFlags.ACC_PUBLIC,
        deprecated: Boolean = false,
        codeLen: Int = 24,
        instructions: List<BytecodeInstruction> = emptyList()
    ) = MethodInfo(
        name = name,
        descriptor = desc,
        readableSignature = "$ret $name(${params.joinToString(", ")})",
        returnType = ret,
        parameterTypes = params,
        accessFlags = flags,
        visibility = Visibility.fromAccessFlags(flags),
        modifiers = AccessFlags.decodeMember(flags, isMethod = true),
        deprecated = deprecated,
        code = if ((flags and AccessFlags.ACC_ABSTRACT) != 0) null else CodeInfo(
            maxStack = 3,
            maxLocals = params.size + 1,
            codeLength = codeLen,
            instructions = instructions,
            exceptionTable = emptyList()
        )
    )

    private fun field(
        name: String,
        desc: String,
        readable: String,
        flags: Int = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_STATIC or AccessFlags.ACC_FINAL,
        deprecated: Boolean = false
    ) = FieldInfo(
        name = name,
        descriptor = desc,
        readableType = readable,
        accessFlags = flags,
        visibility = Visibility.fromAccessFlags(flags),
        modifiers = AccessFlags.decodeMember(flags, isMethod = false),
        deprecated = deprecated
    )

    private val chargeInstructions = listOf(
        BytecodeInstruction(0, 0x2A, "aload_0"),
        BytecodeInstruction(1, 0xB4, "getfield", "#12", "com.acme.pay.PaymentClient.gateway:Lcom/acme/pay/Gateway;"),
        BytecodeInstruction(4, 0x2B, "aload_1"),
        BytecodeInstruction(5, 0xB8, "invokestatic", "#19", "com.acme.pay.RiskGuard.verify(Lcom/acme/pay/ChargeRequest;)V"),
        BytecodeInstruction(8, 0x2B, "aload_1"),
        BytecodeInstruction(9, 0xB9, "invokeinterface", "#24, 2", "com.acme.pay.Gateway.submit(Lcom/acme/pay/ChargeRequest;)Lcom/acme/pay/Receipt;"),
        BytecodeInstruction(14, 0x4E, "astore_3"),
        BytecodeInstruction(15, 0x2D, "aload_3"),
        BytecodeInstruction(16, 0xB6, "invokevirtual", "#31", "com.acme.pay.Receipt.isApproved()Z"),
        BytecodeInstruction(19, 0x99, "ifeq", "27"),
        BytecodeInstruction(22, 0x2D, "aload_3"),
        BytecodeInstruction(23, 0xB0, "areturn"),
        BytecodeInstruction(27, 0xBB, "new", "#35", "com.acme.pay.DeclinedException"),
        BytecodeInstruction(30, 0x59, "dup"),
        BytecodeInstruction(31, 0x2D, "aload_3"),
        BytecodeInstruction(32, 0xB7, "invokespecial", "#38", "com.acme.pay.DeclinedException.<init>(Lcom/acme/pay/Receipt;)V"),
        BytecodeInstruction(35, 0xBF, "athrow")
    )

    fun baselineV1(): List<ClassSnapshot> = listOf(
        ClassSnapshot(
            className = "com.acme.pay.PaymentClient",
            simpleName = "PaymentClient",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 61,
            javaRelease = "Java 17",
            accessFlags = AccessFlags.ACC_PUBLIC,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public"),
            superClass = "java.lang.Object",
            interfaces = listOf("java.lang.AutoCloseable"),
            sourceFile = "PaymentClient.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 94,
            fields = listOf(
                field("DEFAULT_TIMEOUT_MS", "J", "long", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_STATIC or AccessFlags.ACC_FINAL),
                field("maxRetries", "I", "int", AccessFlags.ACC_PUBLIC)
            ),
            methods = listOf(
                method("charge", "(Lcom/acme/pay/ChargeRequest;)Lcom/acme/pay/Receipt;", "com.acme.pay.Receipt", listOf("com.acme.pay.ChargeRequest"), codeLen = 36, instructions = chargeInstructions),
                method("refund", "(Ljava/lang/String;J)Z", "boolean", listOf("java.lang.String", "long"), codeLen = 42),
                method("legacyPing", "()V", "void", emptyList(), codeLen = 12),
                method("close", "()V", "void", emptyList(), codeLen = 18)
            ),
            totalBytecodeSize = 108
        ),
        ClassSnapshot(
            className = "com.acme.pay.Gateway",
            simpleName = "Gateway",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 61,
            javaRelease = "Java 17",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_INTERFACE or AccessFlags.ACC_ABSTRACT,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "interface"),
            superClass = "java.lang.Object",
            interfaces = emptyList(),
            sourceFile = "Gateway.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 32,
            fields = emptyList(),
            methods = listOf(
                method("submit", "(Lcom/acme/pay/ChargeRequest;)Lcom/acme/pay/Receipt;", "com.acme.pay.Receipt", listOf("com.acme.pay.ChargeRequest"), flags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_ABSTRACT)
            ),
            totalBytecodeSize = 0
        ),
        ClassSnapshot(
            className = "com.acme.pay.LegacyTokenSigner",
            simpleName = "LegacyTokenSigner",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 55,
            javaRelease = "Java 11",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "final"),
            superClass = "java.lang.Object",
            interfaces = emptyList(),
            sourceFile = "LegacyTokenSigner.java",
            deprecated = true,
            annotations = emptyList(),
            constantPoolSize = 48,
            fields = emptyList(),
            methods = listOf(
                method("sign", "(Ljava/lang/String;)Ljava/lang/String;", "java.lang.String", listOf("java.lang.String"), codeLen = 64)
            ),
            totalBytecodeSize = 64
        ),
        ClassSnapshot(
            className = "com.acme.pay.Receipt",
            simpleName = "Receipt",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 61,
            javaRelease = "Java 17",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "final"),
            superClass = "java.lang.Object",
            interfaces = listOf("java.io.Serializable"),
            sourceFile = "Receipt.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 56,
            fields = listOf(
                field("id", "Ljava/lang/String;", "java.lang.String", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL),
                field("amountCents", "I", "int", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL)
            ),
            methods = listOf(
                method("isApproved", "()Z", "boolean", emptyList(), codeLen = 8)
            ),
            totalBytecodeSize = 8
        )
    )

    fun targetV2(): List<ClassSnapshot> = listOf(
        ClassSnapshot(
            className = "com.acme.pay.PaymentClient",
            simpleName = "PaymentClient",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 65,
            javaRelease = "Java 21",
            accessFlags = AccessFlags.ACC_PUBLIC,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public"),
            superClass = "java.lang.Object",
            interfaces = listOf("java.lang.AutoCloseable", "com.acme.pay.TelemetryAware"),
            sourceFile = "PaymentClient.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 118,
            fields = listOf(
                field("DEFAULT_TIMEOUT_MS", "J", "long", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_STATIC or AccessFlags.ACC_FINAL),
                field("maxRetries", "I", "int", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL)
            ),
            methods = listOf(
                method("charge", "(Lcom/acme/pay/ChargeRequest;)Lcom/acme/pay/Receipt;", "com.acme.pay.Receipt", listOf("com.acme.pay.ChargeRequest"), codeLen = 58, instructions = chargeInstructions),
                method("refund", "(Ljava/lang/String;J)Z", "boolean", listOf("java.lang.String", "long"), codeLen = 42, deprecated = true),
                method("captureAsync", "(Ljava/lang/String;)Ljava/util/concurrent/CompletableFuture;", "java.util.concurrent.CompletableFuture", listOf("java.lang.String"), codeLen = 30),
                method("close", "()V", "void", emptyList(), codeLen = 18)
            ),
            totalBytecodeSize = 148
        ),
        ClassSnapshot(
            className = "com.acme.pay.Gateway",
            simpleName = "Gateway",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 65,
            javaRelease = "Java 21",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_INTERFACE or AccessFlags.ACC_ABSTRACT,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "interface"),
            superClass = "java.lang.Object",
            interfaces = emptyList(),
            sourceFile = "Gateway.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 40,
            fields = emptyList(),
            methods = listOf(
                method("submit", "(Lcom/acme/pay/ChargeRequest;)Lcom/acme/pay/Receipt;", "com.acme.pay.Receipt", listOf("com.acme.pay.ChargeRequest"), flags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_ABSTRACT),
                method("healthCheck", "()Z", "boolean", emptyList(), flags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_ABSTRACT)
            ),
            totalBytecodeSize = 0
        ),
        ClassSnapshot(
            className = "com.acme.pay.Receipt",
            simpleName = "Receipt",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 65,
            javaRelease = "Java 21",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "final"),
            superClass = "java.lang.Object",
            interfaces = listOf("java.io.Serializable"),
            sourceFile = "Receipt.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 62,
            fields = listOf(
                field("id", "Ljava/lang/String;", "java.lang.String", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL),
                field("amountCents", "J", "long", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL),
                field("currency", "Ljava/lang/String;", "java.lang.String", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL)
            ),
            methods = listOf(
                method("isApproved", "()Z", "boolean", emptyList(), codeLen = 8)
            ),
            totalBytecodeSize = 8
        ),
        ClassSnapshot(
            className = "com.acme.pay.IdempotencyKey",
            simpleName = "IdempotencyKey",
            packageName = "com.acme.pay",
            minorVersion = 0,
            majorVersion = 65,
            javaRelease = "Java 21",
            accessFlags = AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL,
            visibility = Visibility.PUBLIC,
            modifiers = listOf("public", "final"),
            superClass = "java.lang.Object",
            interfaces = emptyList(),
            sourceFile = "IdempotencyKey.kt",
            deprecated = false,
            annotations = emptyList(),
            constantPoolSize = 29,
            fields = listOf(
                field("value", "Ljava/lang/String;", "java.lang.String", AccessFlags.ACC_PUBLIC or AccessFlags.ACC_FINAL)
            ),
            methods = listOf(
                method("asHeader", "()Ljava/lang/String;", "java.lang.String", emptyList(), codeLen = 14)
            ),
            totalBytecodeSize = 14
        )
    )
}
