#!/usr/bin/env bash
set -euo pipefail
source qa/mysql/guard.sh
mkdir -p qa-evidence
qa_mysql -e 'SELECT VERSION(),DATABASE(),@@transaction_isolation,@@sql_mode' | tee qa-evidence/mysql-version.txt
# Override the test profile's H2 settings at higher precedence.
export SPRING_DATASOURCE_URL="$QA_JDBC"
export SPRING_DATASOURCE_USERNAME=mobilehub_qa
export SPRING_DATASOURCE_PASSWORD="$MYSQL_PWD"
export SPRING_JPA_HIBERNATE_DDL_AUTO=create-drop
bash ./mvnw -B clean verify "-Dspring.datasource.url=$QA_JDBC" -Dspring.datasource.username=mobilehub_qa "-Dspring.datasource.password=$MYSQL_PWD" -Dspring.jpa.hibernate.ddl-auto=create-drop 2>&1 | tee qa-evidence/regression.log
python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as E
suites=[E.parse(p).getroot() for p in Path("target/surefire-reports").glob("TEST-*.xml")]
total={key:sum(int(s.get(key,"0")) for s in suites) for key in ("tests","failures","errors","skipped")}
print(total)
assert total == {"tests":58,"failures":0,"errors":0,"skipped":0}, total
assert any(s.get("name","").endswith("MySqlIsolationTest") and s.get("tests")=="3" for s in suites)
PY
