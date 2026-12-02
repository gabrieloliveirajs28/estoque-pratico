#!/bin/sh
set -eu

# Render fornece a URI interna completa. O driver JDBC recebe as credenciais à parte.
if [ -n "${RENDER_DATABASE_URL:-}" ]; then
    case "$RENDER_DATABASE_URL" in
        postgresql://*@*/*) export DB_URL="jdbc:postgresql://${RENDER_DATABASE_URL##*@}" ;;
        *) echo "Formato inválido da URI interna do Render Postgres." >&2; exit 1 ;;
    esac
    unset RENDER_DATABASE_URL
fi
exec java -jar /app/app.jar
