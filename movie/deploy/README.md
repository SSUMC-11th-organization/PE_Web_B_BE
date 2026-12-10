# 10주차 AWS 배포 순서

기존 EC2와 RDS를 사용합니다. 아래 작업은 사용자가 직접 실행합니다. 배포 완료는 외부 API 응답을 확인한 뒤에만 기록합니다. 별도 테스트용 DB 또는 비어 있는 실습 DB를 사용하고, 기존 실제 서비스의 DB·보안 그룹·프로세스를 임의로 변경하지 마세요.

## 1. AWS 콘솔에서 확인

- EC2: 실행 중인지, 현재 퍼블릭 IPv4, OS, 보안 그룹, VPC를 확인합니다. 아래 설치 명령은 Amazon Linux 2023 기준입니다.
- RDS: MySQL인지, 사용 가능 상태인지, 엔드포인트와 DB 포트, VPC, 퍼블릭 액세스 여부를 확인합니다.
- EC2/RDS는 같은 VPC에 둡니다. RDS는 비공개로 두고, RDS의 TCP 3306 인바운드 소스에 **EC2의 보안 그룹 ID**를 지정합니다.
- SSH 22는 내 IP만 허용합니다. 앱 TCP 8080은 실습 요청자의 IP에서 접근 가능하게 합니다. 다른 사람도 접속해야 한다면 그 범위를 목적에 맞게 정합니다. DB 3306을 인터넷 전체에 열지 않습니다.
- Billing에서 EC2/RDS/EBS/공개 IPv4/스냅샷 등의 비용과 잔여 크레딧을 확인하고 예산 알림을 설정합니다. 기존 자원도 무료라고 가정하지 않습니다.

같은 VPC 및 보안 그룹 연결 원리는 [AWS 공식 연결 안내](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/ec2-rds-connect.html)를 참고하세요.

## 2. 로컬 PowerShell에서 EC2 연결

아래 세 값은 본인의 값으로 바꿉니다. pem 파일 내용이나 DB 비밀번호를 채팅에 보내지 않습니다.

```powershell
$keyFile = 'C:\본인경로\키파일.pem'
$ec2Address = 'EC2_공개_IP'
$sshUser = 'ec2-user'
ssh -i $keyFile "$sshUser@$ec2Address"
```

Ubuntu라면 SSH 사용자는 보통 `ubuntu`이며 아래 Amazon Linux용 설치 명령을 그대로 사용하지 않습니다. Windows에서는 chmod 대신 필요한 경우 pem의 Windows 파일 접근 권한을 확인하세요.

## 3. EC2 안에서 런타임 준비

```bash
cat /etc/os-release
java -version
```

Amazon Linux 2023이고 Java 21이 없다면:

```bash
sudo dnf install -y java-21-amazon-corretto-headless mariadb105
java -version
mysql --version
mkdir -p ~/movie-week10
```

Java 버전은 21이어야 합니다. `mariadb105`는 여기서 RDS에 접속하는 클라이언트 용도이며 EC2에 DB 서버를 설치하는 것이 아닙니다. 이미 설치돼 있으면 재설치할 필요가 없습니다. [Corretto 설치 안내](https://docs.aws.amazon.com/corretto/latest/corretto-21-ug/amazon-linux-install.html), [RDS 클라이언트 설치 안내](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/mysql-install-cli.html)

## 4. 로컬 PowerShell에서 파일 업로드

EC2 SSH 창은 열어두고 다른 로컬 PowerShell을 엽니다.

```powershell
cd C:\dev\UMC\PE_Web_B_BE\movie
# 로컬 코드가 변경됐다면 테스트를 포함해 다시 빌드합니다.
.\gradlew.bat clean build

$keyFile = 'C:\본인경로\키파일.pem'
$ec2Address = 'EC2_공개_IP'
$sshUser = 'ec2-user'
scp -i $keyFile .\build\libs\movie-app.jar .\deploy\run-prod.sh .\deploy\01-tables.sql "${sshUser}@${ec2Address}:~/movie-week10/"
```

업로드하는 것은 `movie-app.jar`입니다. `*-plain.jar`는 실행용 파일이 아닙니다. 비밀번호가 들어간 파일은 업로드하지 않습니다. 압축 배포본을 쓰고 싶다면 `build/distributions/movie-week10.zip`에도 같은 배포 파일이 들어 있습니다.

## 5. EC2에서 RDS 스키마 확인·준비

EC2 SSH 창에서 실행합니다.

```bash
cd ~/movie-week10
read -r -p 'RDS endpoint: ' RDS_HOST
read -r -p 'DB user: ' RDS_USER
mysql -h "$RDS_HOST" -P 3306 -u "$RDS_USER" -p
```

비밀번호는 프롬프트에 입력합니다. 연결되면 MySQL 안에서:

```sql
SHOW DATABASES;
```

기존에 영화 앱용 DB가 있다면 그 DB 이름을 사용합니다. `umc_movie`와 `movie_db`는 서로 다른 이름이므로 앱 실행 때도 같은 이름을 입력해야 합니다. 실습용 DB가 전혀 없고 생성 권한이 있는 경우에만:

```sql
CREATE DATABASE IF NOT EXISTS umc_movie CHARACTER SET utf8mb4;
```

선택할 DB가 `umc_movie`인 예시:

```sql
USE umc_movie;
SHOW TABLES;
SOURCE /home/ec2-user/movie-week10/01-tables.sql;
SHOW CREATE TABLE member;
SHOW CREATE TABLE rating;
SHOW CREATE TABLE favorite;
exit
```

`SOURCE`는 **실제 파일의 절대 경로**를 사용합니다. Ubuntu 또는 다른 홈 경로라면 수정합니다. 이 SQL에는 DROP·더미 데이터·다른 DB로 전환하는 USE가 없습니다. 기존 테이블이 있으면 CREATE IF NOT EXISTS가 건너뛰므로, 기존 테이블 구조가 틀린 경우까지 고쳐주지는 않습니다. 그 경우 validate 오류를 확인하고 실제 데이터에 맞는 변경을 별도로 검토합니다.

## 6. EC2에서 앱 실행

아래 명령으로 실습용 무작위 JWT 키를 생성하고, 본인이 안전한 곳에 보관하세요. 다시 시작할 때 같은 키를 사용하면 기존 토큰의 서명 검증이 유지됩니다. 키를 캡처하거나 Git에 넣지 마세요.

```bash
openssl rand -base64 48
bash ~/movie-week10/run-prod.sh
```

스크립트가 다음을 차례로 물어봅니다.

| 입력 | 넣을 값 |
| --- | --- |
| RDS endpoint | RDS 콘솔의 엔드포인트, 포트나 http:// 없이 입력 |
| DB name | 위에서 확인한 실제 DB 이름 |
| DB user / password | RDS에 접속 가능한 계정 / 비밀번호 |
| Frontend Origin | `http://localhost:5173` 또는 실제 프론트 Origin. 경로 없이 입력 |
| JWT secret | 위에서 생성한 키. 화면에는 표시되지 않음 |

환경변수로 prod 프로필과 DB/Origin/JWT 값을 전달하고 nohup으로 실행합니다. 비밀번호와 키는 파일에 저장하지 않습니다. `.env.example`은 이름 참고용일 뿐, 자동으로 읽지 않습니다. 재부팅 뒤 자동 시작은 이 실습 스크립트의 범위 밖입니다.

```bash
tail -n 60 ~/movie-week10/movie-app.log
curl -I http://localhost:8080/swagger-ui/index.html
```

`Started MovieApplication`과 HTTP 응답을 확인합니다. 스크립트가 PID를 출력했다는 것만으로 실행 성공은 아닙니다. DB 이름/계정/보안 그룹/포트/스키마 오류가 있으면 로그를 확인합니다. 포트가 이미 사용 중이면 기존 프로세스를 확인하고, 무관한 프로세스를 종료하지 않습니다.

## 7. 내 컴퓨터에서 배포 주소 확인

브라우저에서 **EC2의 공개 IP**로 접속합니다.

```text
http://EC2_공개_IP:8080/swagger-ui/index.html
```

새 테스트 계정을 사용해 다음 순서로 확인합니다.

1. POST /members: 새 이메일·닉네임으로 가입 → 201. 응답의 memberId 기록.
2. POST /auth/login: 가입한 정보로 로그인 → 200. 토큰은 Authorize에 입력.
3. Authorize Logout 후 GET /members/me → 401 AUTH401_2.
4. 토큰 등록 후 GET /members/me → 200.
5. GET /favorites → 200, 새 회원이면 result=[].
6. POST /favorites, Body `{"movieId":550}` → 201.
7. GET /favorites/550 → isFavorite=true, GET /favorites → 등록한 목록.
8. 같은 영화를 다시 등록 → 409 FAVORITE409_1.
9. POST /ratings, Body `{"movieId":550,"score":5,"comment":"배포 확인"}` → 201.
10. GET /members/{가입 응답의 memberId}/ratings → 저장한 평점 확인.

SSH에서 `exit`로 연결을 닫고, 내 컴퓨터 브라우저에서 GET /members/me나 목록을 **다시 실행**합니다. 캐시된 화면만 보는 것이 아니라 서버가 계속 응답하는지 확인합니다.

## 8. 프론트 Origin과 브라우저 CORS

Swagger는 서버와 같은 Origin이므로 Swagger 성공만으로 프론트 CORS 성공이 입증되지는 않습니다. 실제 프론트의 API 기본 주소를 `http://EC2_공개_IP:8080`으로 바꾸고 브라우저에서 호출해 Network/Console로 확인합니다. CORS 설정만 서버 수준에서 점검하려면 실제 값을 넣고:

```bash
curl -i -X OPTIONS 'http://EC2_공개_IP:8080/favorites' \
  -H 'Origin: http://localhost:5173' \
  -H 'Access-Control-Request-Method: POST' \
  -H 'Access-Control-Request-Headers: authorization,content-type'
```

`Access-Control-Allow-Origin`이 요청한 프론트 Origin과 같은지 확인합니다. HTTPS 프론트가 HTTP API를 호출하는 혼합 콘텐츠 문제는 CORS 허용으로 해결되지 않습니다. 이번 필수미션은 HTTP API 배포가 목표이며 HTTPS 프론트 연결에는 API의 HTTPS 구성이 추가로 필요합니다.

## 9. 제출 캡처·정리

필수: 외부 API 주소, 빌드 결과와 테스트 통과, 회원가입 201·로그인 200·인증 조회·평점 또는 즐겨찾기 등록 응답, 비용 확인·정리 계획, 실제 문제 해결 기록, 짧은 최종 회고입니다. 요청/응답을 캡처할 때 비밀번호·JWT·키 파일·DB 접속 정보는 가리세요. 7주차와 달리 10주차 토큰은 노출하지 않습니다.

노션 틀과 핵심 키워드는 `docs/week10-record.md`를 사용합니다. AWS 실행·외부 검증은 직접 완료한 뒤 체크하세요.

공유 자원은 삭제하지 않습니다. 본인 실습 자원이라면 사용 종료 시각과 EC2/RDS/남은 EBS·스냅샷·IPv4 정리 대상을 기록합니다. RDS 정지는 영구 중지가 아니며 자동 재시작 및 저장소 비용이 있으므로 정리 완료로 오해하지 마세요. [RDS 정지 안내](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_StopInstance.html), [AWS 사용량 확인](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/tracking-free-tier-usage.html)
