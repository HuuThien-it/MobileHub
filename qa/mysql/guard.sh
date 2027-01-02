#!/usr/bin/env bash
# This script only accepts the dedicated ephemeral GitHub Actions service.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${MOBILEHUB_MYSQL_QA:-}" == true ]]
[[ "${QA_MYSQL_PORT:-}" =~ ^[0-9]+$ ]]
export MYSQL_PWD="mobilehub-qa-fixture-only"
qa_mysql() {
  mysql --protocol=tcp --host=127.0.0.1 --port="$QA_MYSQL_PORT" --user=mobilehub_qa --database=mobilehub_mysql_qa --batch --skip-column-names "$@"
}
read -r db version <<< "$(qa_mysql -e 'SELECT DATABASE(),VERSION()')"
[[ "$db" == mobilehub_mysql_qa && "$version" == 8.0.* && "$version" != *MariaDB* ]]
printf 'Verified ephemeral MySQL %s, database %s, host 127.0.0.1:%s\n' "$version" "$db" "$QA_MYSQL_PORT"
export QA_JDBC="jdbc:mysql://127.0.0.1:$QA_MYSQL_PORT/mobilehub_mysql_qa?allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC"
