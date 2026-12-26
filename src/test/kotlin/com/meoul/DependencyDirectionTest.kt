
package com.meoul

import com.lemonappdev.konsist.api.Konsist
import com.meoul.architecture.ImportRule
import com.meoul.architecture.SourceFile
import com.meoul.architecture.SourceImport
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class DependencyDirectionTest {
    private val scope = Konsist.scopeFromProduction()

    /**
     * 운영 코드에 @Entity 클래스가 하나 이상 존재하는지 검사한다.
     */
    @Test
    fun `운영 코드에서 Entity를 하나 이상 발견해야 한다`() {
        val entities =
            scope
                .classes()
                .filter { it.hasAnnotationWithName("Entity") }

        assertTrue(
            entities.isNotEmpty(),
            "운영 코드에서 @Entity 클래스를 하나도 찾지 못했습니다.",
        )
    }

    /**
     * 다른 도메인의 Entity, Repository, Controller 및
     * global 패키지의 도메인 참조를 검사한다.
     */
    @Test
    fun `금지된 도메인 의존성을 참조하지 않는다`() {
        val files =
            scope.files.mapNotNull { file ->
                val packageName = file.packagee?.name ?: return@mapNotNull null

                SourceFile(
                    packageName = packageName,
                    imports =
                        file.imports.map { imported ->
                            SourceImport(
                                name = imported.name,
                                isWildcard = imported.isWildcard,
                            )
                        },
                    content = File(file.path).readText(),
                )
            }

        val violations =
            ImportRule.findViolations(
                files = files,
                restrictedTypes = findRestrictedTypes(),
            )

        assertTrue(
            violations.isEmpty(),
            "금지된 도메인 의존성을 참조하고 있습니다: $violations",
        )
    }

    /**
     * 다른 도메인에서 직접 참조할 수 없는 타입을 수집한다.
     *
     * Entity: @Entity 클래스
     * Repository: 이름이 Repository로 끝나는 클래스 또는 인터페이스
     * Controller: 이름이 Controller로 끝나는 클래스
     */
    private fun findRestrictedTypes(): Set<String> {
        val classTypes =
            scope
                .classes()
                .filter {
                    it.hasAnnotationWithName("Entity") ||
                        it.hasAnnotationWithName("RestController") ||
                        it.name.endsWith("Controller") ||
                        it.name.endsWith("Repository")
                }.mapNotNull { declaration ->
                    declaration.packagee?.name?.let { packageName ->
                        "$packageName.${declaration.name}"
                    }
                }

        val interfaceTypes =
            scope
                .interfaces()
                .filter { it.name.endsWith("Repository") }
                .mapNotNull { declaration ->
                    declaration.packagee?.name?.let { packageName ->
                        "$packageName.${declaration.name}"
                    }
                }

        return (classTypes + interfaceTypes).toSet()
    }
}
