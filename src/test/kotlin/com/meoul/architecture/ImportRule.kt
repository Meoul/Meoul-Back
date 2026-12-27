package com.meoul.architecture

data class SourceImport(
    val name: String,
    val isWildcard: Boolean = false,
)

data class SourceFile(
    val packageName: String,
    val imports: List<SourceImport>,
    val content: String,
    val filePath: String = "<unknown>",
)

data class RestrictedTypeCandidate(
    val fullyQualifiedName: String,
    val isClass: Boolean,
    val isEntity: Boolean = false,
    val isRestController: Boolean = false,
)

data class ImportViolation(
    val sourceFilePath: String,
    val sourcePackage: String,
    val importedType: String,
    val reason: String,
)

object ImportRule {
    private val packageRegex =
        Regex("""(?m)^\s*package\s+([\w.]+)""")

    private val importRegex =
        Regex("""(?m)^\s*import\s+([\w.*]+)""")

    fun parse(
        source: String,
        filePath: String = "<unknown>",
    ): SourceFile {
        val packageName =
            packageRegex
                .find(source)
                ?.groupValues
                ?.get(1)
                ?: error("Kotlin 파일에서 package 선언을 찾을 수 없습니다.")

        val imports =
            importRegex
                .findAll(source)
                .map { match ->
                    val importName = match.groupValues[1]

                    SourceImport(
                        name = importName.removeSuffix(".*"),
                        isWildcard = importName.endsWith(".*"),
                    )
                }.toList()

        return SourceFile(
            packageName = packageName,
            imports = imports,
            content = source,
            filePath = filePath,
        )
    }

    fun findRestrictedTypes(declarations: List<RestrictedTypeCandidate>): Set<String> =
        declarations
            .filter { declaration ->
                val name = declaration.fullyQualifiedName.substringAfterLast(".")

                declaration.isEntity ||
                    declaration.isRestController ||
                    (
                        declaration.isClass &&
                            (name.endsWith("Repository") || name.endsWith("Controller"))
                    ) ||
                    (!declaration.isClass && name.endsWith("Repository"))
            }.map { it.fullyQualifiedName }
            .toSet()

    /**
     * 도메인 간 의존성과 global 패키지의 도메인 참조를 검사한다.
     * import 및 완전 수식 타입 참조를 모두 검사한다.
     */
    fun findViolations(
        files: List<SourceFile>,
        restrictedTypes: Set<String>,
    ): List<ImportViolation> =
        files
            .flatMap { file ->
                val sourceDomain = domainOf(file.packageName)

                val importViolations =
                    file.imports.mapNotNull { imported ->
                        val targetDomain = domainOfImport(imported.name)

                        when {
                            sourceDomain == "global" &&
                                targetDomain != null &&
                                targetDomain != "global" ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    sourceFilePath = file.filePath,
                                    importedType = imported.name,
                                    reason = "global 패키지는 도메인 패키지를 참조할 수 없습니다.",
                                )

                            sourceDomain != null &&
                                sourceDomain != "global" &&
                                targetDomain != null &&
                                targetDomain != sourceDomain &&
                                importsRestrictedType(imported, restrictedTypes) ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    sourceFilePath = file.filePath,
                                    importedType = imported.name,
                                    reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                                )

                            else -> null
                        }
                    }

                val codeContent =
                    maskCommentsAndStrings(file.content)
                        .lineSequence()
                        .filterNot {
                            it.trimStart().startsWith("import ") ||
                                it.trimStart().startsWith("package ")
                        }.joinToString("\n")

                val qualifiedViolations =
                    restrictedTypes.mapNotNull { restrictedType ->
                        val targetDomain = domainOfImport(restrictedType)

                        if (
                            sourceDomain != null &&
                            sourceDomain != "global" &&
                            targetDomain != null &&
                            targetDomain != sourceDomain &&
                            qualifiedTypeRegex(restrictedType)
                                .containsMatchIn(codeContent)
                        ) {
                            ImportViolation(
                                sourcePackage = file.packageName,
                                sourceFilePath = file.filePath,
                                importedType = restrictedType,
                                reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                            )
                        } else {
                            null
                        }
                    }

                val globalQualifiedViolations =
                    if (sourceDomain == "global") {
                        Regex(
                            """(?<![\w])com\s*\.\s*meoul\s*\.\s*(?!global(?:\s*\.\s*|\b))[\w]+(?:\s*\.\s*[\w]+)*""",
                        ).findAll(codeContent)
                            .map { match ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    sourceFilePath = file.filePath,
                                    importedType = match.value,
                                    reason = "global 패키지는 도메인 패키지를 참조할 수 없습니다.",
                                )
                            }.toList()
                    } else {
                        emptyList()
                    }

                importViolations +
                    qualifiedViolations +
                    globalQualifiedViolations
            }.distinct()

    private fun domainOf(packageName: String): String? {
        if (!packageName.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return packageName
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    private fun domainOfImport(imported: String): String? {
        if (!imported.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return imported
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    /**
     * 단일 import, wildcard import, alias import를 검사한다.
     */
    private fun importsRestrictedType(
        imported: SourceImport,
        restrictedTypes: Set<String>,
    ): Boolean =
        restrictedTypes.any { restrictedType ->
            if (imported.isWildcard) {
                imported.name == restrictedType.substringBeforeLast(".")
            } else {
                imported.name == restrictedType ||
                    imported.name.startsWith("$restrictedType.")
            }
        }

    private const val BASE_PACKAGE_PREFIX = "com.meoul."

    private fun maskCommentsAndStrings(source: String): String = SourceMasker(source).mask()

    /**
     * 주석과 문자열 본문은 마스킹하되, 문자열 템플릿의 ${...} 식은 검사 대상으로 남긴다.
     */
    private class SourceMasker(
        private val source: String,
    ) {
        private val result = source.toCharArray()

        fun mask(): String {
            scanCode(start = 0, stopAtClosingBrace = false)
            return String(result)
        }

        /**
         * Kotlin 코드 영역을 순회한다. stopAtClosingBrace가 true이면
         * 템플릿 식의 최상위 닫는 중괄호에서 순회를 종료한다.
         */
        private fun scanCode(
            start: Int,
            stopAtClosingBrace: Boolean,
        ): Int {
            var index = start
            var braceDepth = 0

            while (index < source.length) {
                when {
                    source.startsWith("//", index) -> {
                        mask(index)
                        mask(index + 1)
                        index += 2
                        while (index < source.length && source[index] != '\n' && source[index] != '\r') {
                            mask(index)
                            index++
                        }
                    }

                    source.startsWith("/*", index) -> {
                        index = scanBlockComment(index)
                    }

                    source.startsWith("\"\"\"", index) -> {
                        index = scanString(index, raw = true)
                    }

                    source[index] == '"' -> {
                        index = scanString(index, raw = false)
                    }

                    source[index] == '\'' -> {
                        index = scanCharLiteral(index)
                    }

                    stopAtClosingBrace && source[index] == '}' -> {
                        if (braceDepth == 0) {
                            mask(index)
                            return index + 1
                        }
                        braceDepth--
                        index++
                    }

                    stopAtClosingBrace && source[index] == '{' -> {
                        braceDepth++
                        index++
                    }

                    else -> index++
                }
            }

            return index
        }

        private fun scanBlockComment(start: Int): Int {
            var index = start
            var depth = 0

            while (index < source.length) {
                when {
                    source.startsWith("/*", index) -> {
                        mask(index)
                        mask(index + 1)
                        depth++
                        index += 2
                    }

                    source.startsWith("*/", index) -> {
                        mask(index)
                        mask(index + 1)
                        depth--
                        index += 2
                        if (depth == 0) return index
                    }

                    else -> {
                        mask(index)
                        index++
                    }
                }
            }

            return index
        }

        private fun scanString(
            start: Int,
            raw: Boolean,
        ): Int {
            val delimiterLength = if (raw) 3 else 1
            repeat(delimiterLength) { mask(start + it) }
            var index = start + delimiterLength

            while (index < source.length) {
                when {
                    source.startsWith("\${", index) -> {
                        mask(index)
                        mask(index + 1)
                        index = scanCode(index + 2, stopAtClosingBrace = true)
                    }

                    raw && source.startsWith("\"\"\"", index) -> {
                        // 종료 구분자 뒤에 따옴표가 연속되어도 문자열 종료 지점 전체를 소비한다.
                        while (index < source.length && source[index] == '"') {
                            mask(index)
                            index++
                        }
                        return index
                    }

                    !raw && source[index] == '\\' -> {
                        mask(index)
                        if (index + 1 < source.length) mask(index + 1)
                        index += 2
                    }

                    !raw && source[index] == '"' -> {
                        mask(index)
                        return index + 1
                    }

                    else -> {
                        mask(index)
                        index++
                    }
                }
            }

            return index
        }

        private fun scanCharLiteral(start: Int): Int {
            var index = start
            mask(index)
            index++

            while (index < source.length) {
                when {
                    source[index] == '\\' -> {
                        mask(index)
                        if (index + 1 < source.length) mask(index + 1)
                        index += 2
                    }

                    source[index] == '\'' -> {
                        mask(index)
                        return index + 1
                    }

                    else -> {
                        mask(index)
                        index++
                    }
                }
            }

            return index
        }

        private fun mask(index: Int) {
            if (source[index] != '\n' && source[index] != '\r') {
                result[index] = ' '
            }
        }
    }

    private fun qualifiedTypeRegex(qualifiedName: String): Regex {
        val pattern =
            qualifiedName
                .split(".")
                .joinToString("""\s*\.\s*""") { Regex.escape(it) }

        return Regex("""(?<![\w])$pattern(?![\w])""")
    }
}
