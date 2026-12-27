
package com.meoul

import com.lemonappdev.konsist.api.Konsist
import com.meoul.architecture.ImportRule
import com.meoul.architecture.RestrictedTypeCandidate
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
                    filePath = file.path,
                )
            }

        val declarations =
            scope.classes().mapNotNull { declaration ->
                declaration.fullyQualifiedName?.let { name ->
                    RestrictedTypeCandidate(
                        fullyQualifiedName = name,
                        isClass = true,
                        isEntity = declaration.hasAnnotationWithName("Entity"),
                        isRestController = declaration.hasAnnotationWithName("RestController"),
                    )
                }
            } +
                scope.interfaces().mapNotNull { declaration ->
                    declaration.fullyQualifiedName?.let { name ->
                        RestrictedTypeCandidate(
                            fullyQualifiedName = name,
                            isClass = false,
                        )
                    }
                }

        val violations =
            ImportRule.findViolations(
                files = files,
                restrictedTypes = ImportRule.findRestrictedTypes(declarations),
            )

        assertTrue(
            violations.isEmpty(),
            "금지된 도메인 의존성을 참조하고 있습니다: $violations",
        )
    }
}
