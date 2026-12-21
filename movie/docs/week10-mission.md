# 10주차 미션 — EC2 · RDS 배포

## 키워드
- **개발/운영 환경**: 개발은 로컬(`local` 프로필), 운영은 EC2+RDS(`prod` 프로필). 운영은 `ddl-auto: validate`로 스키마 검증만 함.
- **빌드 산출물**: `./gradlew build`로 만든 실행용 JAR. EC2에서 `java -jar`로 실행 (NestJS는 `dist`).
- **EC2와 RDS**: EC2는 앱이 도는 서버, RDS는 AWS가 관리하는 MySQL.
- **VPC와 보안 그룹**: VPC는 사설 네트워크, 보안 그룹은 방화벽. RDS 3306은 EC2 보안 그룹에서만 허용, 퍼블릭 액세스 끔.
- **환경변수와 비밀 값**: DB 비밀번호·JWT 비밀키는 코드에 안 쓰고 실행 시 환경변수로 넣음.
- **CORS와 Origin**: Origin은 스킴+호스트+포트. 서버가 허용한 Origin만 브라우저가 응답을 읽음 → `localhost:5173` + `FRONTEND_ORIGIN`.

## 제출
- **배포된 API 주소**: `http://43.201.77.167:8080` (Swagger: `/swagger-ui/index.html`)
- **빌드 결과**: `./gradlew build` → `BUILD SUCCESSFUL`, `demo-0.0.1-SNAPSHOT.jar`(약 61MB)를 EC2에서 `prod` 프로필로 실행.
- **테스트 통과** (19개 통과):
- **핵심 요청/응답** (비밀번호·JWT·키 파일·DB 엔드포인트 가림):
  - 회원가입 `POST /members` → 201:
  - 로그인 `POST /auth/login` → 200:
  - 평점/즐겨찾기 `POST /ratings`, `POST /favorites` → 201:
- **비용 확인**: 서울 리전 기준 월 약 $35 (RDS micro 약 $19 + 스토리지 20GB 약 $2.6 + EC2 t3.micro 약 $9.5 + 퍼블릭 IPv4 약 $3.6). 프리 티어/크레딧 적용 여부는 Billing에서 확인.
- **리소스 정리 계획**: 실습 후 RDS 삭제(최종 스냅샷 X) → EC2 종료 → 보안 그룹·키 페어 삭제 → 다음 날 Billing에서 요금 확인.

## 회고
- EC2 → RDS를 보안 그룹으로만 연결하니 DB를 인터넷에 열지 않고도 배포할 수 있었다.
- SSH 규칙이 IPv6로 잡히거나 JAR 업로드가 끊기는 등, 네트워크·파일 확인이 배포의 절반이었다.
- 비밀 값을 환경변수로 분리하고 `validate`로 시작하니, 운영 설정과 스키마 문제를 시작 시점에 바로 잡을 수 있었다.
