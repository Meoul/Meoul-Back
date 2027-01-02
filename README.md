# Meoul-Back

> 머문 곳에는 여운이 남고, 여운은 울림이 되어 닿는다.

머울의 API 서버입니다.

## 프로젝트 소개

머울은 장소에 노래와 쪽지를 남기고, 그 자리를 지나는 사람이 발견해 듣는 서비스입니다.
한 자리에는 한 노래만 머물고, 그 노래를 가져가려면 내 노래를 놓고 가야 합니다.

## 역할 분담

| 이름 | 담당 |
| --- | --- |
| 두리 | 음악, 별사탕, 결제, 쪽지함, 답장 |
| 말리부 | 핀, 교환, 보관함, 만료 |
| 지니 | 계정, 알림, 기록, 신고, 선물 |

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| 언어, 프레임워크 | Kotlin 2.3, Spring Boot 4.1, Java 21 |
| 빌드 | Gradle (Kotlin DSL) |
| DB | PostgreSQL 17 + PostGIS 3.5, Spring Data JPA, Flyway |
| 로컬 환경 | Docker Compose |
| 인증 | Spring Security (JWT) |
| API 문서 | Swagger (springdoc-openapi) |
| 테스트 | JUnit 5, Testcontainers, Konsist |
| 품질 | ktlint, GitHub Actions, CodeRabbit |

## AI 사용 방안

| 이름 | 사용하는 AI | 활용 방법 |
| --- | --- | --- |
| 공통 | CodeRabbit | PR 자동 리뷰 |
| 두리 | ChatGPT | ERD·API 명세 정합성 검토, 비즈니스 로직 구현 보조, 테스트 코드 작성 및 디버깅 |
| 말리부 | Claude, Claude Code | ERD·API 명세 정합성 검토, 핀·보관함 기능 구현 보조, 동시성 테스트 작성 및 코드 리뷰 |
| 지니 | Claude | ERD·API 명세 정합성 검토, 계정·알림·기록 기능 구현 보조, 푸시 전 코드 점검 |

## 시작하기

Docker가 켜져 있으면 `compose.yaml`의 PostgreSQL(PostGIS)이 함께 뜹니다.

```bash
./gradlew bootRun
```


## 폴더 구조

```
src/main/kotlin/com/meoul/
├── MeoulApplication.kt
├── global/          도메인과 무관한 공통 (설정, 에러, 보안, 웹)
└── {domain}/        도메인 단위 패키지 (컨트롤러, 서비스, 엔티티, 저장소, DTO)
src/main/resources/
├── application.yml
└── db/migration/    Flyway 마이그레이션
```

의존 규칙

- 다른 도메인은 그 도메인의 Service만 부른다. 남의 엔티티, 저장소, 컨트롤러를 직접 쓰지 않는다
- 엔티티는 Service, 컨트롤러를 모른다
- 트랜잭션은 Service 메서드에만 건다
- 엔티티를 응답으로 내보내지 않는다. DTO로 옮긴다
- 테이블을 바꿀 때는 새 마이그레이션을 더한다. 머지된 파일은 고치지 않는다
- 비밀값은 저장소에 넣지 않는다. 운영은 환경 변수, 로컬은 `src/main/resources/application-local.yml`에 두고 커밋하지 않는다

## 작업 규칙

| 항목 | 규칙 |
| --- | --- |
| 브랜치 | `main` 배포, `dev` 개발 통합(기본). 작업은 `{type}/{이슈번호}-{요약}`으로 `dev`에서 분기 |
| 커밋 | `{type}(#{이슈번호}): {요약}` 한 줄, 한국어 |
| 이슈 | 템플릿 3종(기능 개발, 버그 수정, 정리 작업) 중 하나, 라벨 필수 |
| PR | 제목 `[Type] 작업 내용`, 본문 맨 위 `Closes #이슈번호` |
| 타입 | `feat` `fix` `refactor` `docs` `chore` `test` `ci` |

라벨은 타입 하나와 영역 하나를 함께 붙입니다. 예: 엔드포인트 추가는 `feature` + `api`.

올리기 전에 `./gradlew build`(ktlint, 테스트)가 통과해야 합니다. 테스트가 DB 컨테이너를 띄우므로 Docker가 켜져 있어야 합니다. CI도 같은 검사를 돌립니다.

PR을 열면 CodeRabbit이 한국어로 리뷰합니다.

이슈는 노션 작업 보드에 자동으로 올라갑니다. 이슈를 만들면 '할 일', 브랜치를 파거나 PR을 열면 '진행 중', PR이 머지돼 이슈가 닫히면 '완료'가 됩니다. 이슈에 마일스톤을 달면 노션 마일스톤 진행률에 함께 잡힙니다.
