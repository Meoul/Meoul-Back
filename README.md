# Meoul-Back

> 머문 곳에는 여운이 남고, 여운은 울림이 되어 닿는다.

머울의 API 서버입니다.

## 시작하기

Docker가 켜져 있으면 `compose.yaml`의 PostgreSQL(PostGIS)이 함께 뜹니다.

```bash
./gradlew bootRun
```

| 항목 | 버전 |
| --- | --- |
| Kotlin | 2.3 |
| Spring Boot | 4.1 |
| Java | 21 |
| DB | PostgreSQL 17 + PostGIS |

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
