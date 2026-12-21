package com.umc.movie;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * sql/01_schema.sql 로 만든 테이블이 현재 엔티티와 맞는지 확인합니다.
 * 운영(RDS)과 같은 ddl-auto: validate 로 컨텍스트를 띄우므로,
 * 컬럼이 빠졌거나 타입이 다르면 이 테스트가 실패합니다.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:schema_check;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:sql/01_schema.sql"
})
class SchemaValidationTest {

    @Test
    void schemaMatchesEntities() {
        // 컨텍스트가 뜨면 Hibernate validate 를 통과한 것입니다.
    }
}
