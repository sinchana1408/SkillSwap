#!/bin/sh
# The official MySQL entrypoint runs this on a newly initialized data volume.
(
  set -eu
  case "$MYSQL_DATABASE" in ''|*[!a-zA-Z0-9]*) echo 'Database name must be alphanumeric.' >&2; exit 1;; esac
  case "$MYSQL_USER" in ''|*[!a-zA-Z0-9_]*) echo 'Database user must be alphanumeric or underscore.' >&2; exit 1;; esac
  if [ "$MYSQL_USER" = root ]; then echo 'Use a dedicated application user.' >&2; exit 1; fi
  MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket --user=root <<SQL
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '$MYSQL_USER'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES, CREATE TEMPORARY TABLES, LOCK TABLES
  ON ${MYSQL_DATABASE}.* TO '$MYSQL_USER'@'%';
SQL
)
