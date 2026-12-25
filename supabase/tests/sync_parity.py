"""Prints SQL that checks the sync filter against the access rules, for every user in the database.

The sync service reads with a role that bypasses row-level security and decides on its own, from
the sync configuration, which rows each user's phone downloads. The access rules decide what the
same user may read through the backend. The two are written separately, so this check runs the
configuration's own queries for each user and fails if any synced table gives a user a row the
access rules hide, or hides a row the access rules show.

Usage: python3 sync_parity.py path/to/sync-config.yaml | psql -d <test database>

The configuration is read as text, not with a YAML library, so the check needs only python3. It
accepts exactly the shape the file has today (one stream, named `with` subqueries, and
`SELECT * FROM <table> WHERE <column> IN <subquery>` lines, one or more per table, each with any number of
`AND <column> = '<value>'` or `AND <column> IS NULL` after it) and stops with an error on
anything else, so a change to the file's shape cannot silently skip the check.
"""

import re
import sys

WITH_LINE = re.compile(r"^\s+(\w+):\s+(SELECT .+)$")
CONDITION = r"(?: AND \w+ (?:= '\w+'|IS NULL))*"
QUERY_LINE = re.compile(rf"^\s+-\s+SELECT \* FROM (\w+) WHERE (\w+) IN (\w+)({CONDITION})\s*$")
USER_ID = "auth.user_id()"


def read_config(path):
    """Returns ({subquery name: SQL}, [(table, column, subquery name, conditions)]) from the configuration."""
    subqueries, queries = {}, []
    section = None
    with open(path, encoding="utf-8") as config:
        for raw in config:
            line = raw.split("#", 1)[0].rstrip()
            if not line.strip():
                continue
            stripped = line.strip()
            if stripped in ("with:", "queries:"):
                section = stripped
                continue
            if section == "with:" and (match := WITH_LINE.match(line)):
                subqueries[match.group(1)] = match.group(2)
            elif section == "queries:" and (match := QUERY_LINE.match(line)):
                queries.append(match.groups())
            elif stripped.startswith("- ") or section == "with:":
                sys.exit(f"sync_parity: unexpected line in {path}: {stripped}")
            else:
                section = None
    if not subqueries or not queries:
        sys.exit(f"sync_parity: found no stream queries in {path}")
    for table, _, name, _ in queries:
        if name not in subqueries:
            sys.exit(f"sync_parity: {table} uses unknown subquery {name}")
    return subqueries, queries


def owner_sql(subquery):
    """The subquery as the database owner runs it, for the user in psql variable `uid`."""
    if subquery.count(USER_ID) != 1:
        sys.exit(f"sync_parity: expected one {USER_ID} in: {subquery}")
    sql = subquery.replace(USER_ID, "%L")
    return re.sub(r"\bFROM (\w+)", r"FROM public.\1", sql)


def main():
    subqueries, queries = read_config(sys.argv[1])
    tables = sorted({table for table, _, _, _ in queries})
    out = [
        "\\set ON_ERROR_STOP 1",
        "\\set QUIET 1",
        "reset role;",
        "create schema parity;",
        "create table parity.seen (user_id uuid, tbl text, id uuid, source text);",
        "grant usage on schema parity to authenticated;",
        "grant insert on parity.seen to authenticated;",
        # Every synced table is in the configuration, and every configured table is synced.
        "do $$ begin if (select coalesce(array_agg(tablename::text order by tablename), '{}')"
        " from pg_publication_tables where pubname = 'powersync') <> "
        f"array[{', '.join(repr(t) for t in tables)}]::text[] then"
        " raise exception 'FAILED: C2 the sync configuration and the publication list different tables';"
        " end if; end $$;",
    ]
    # What the sync service would send: its own queries, run past the access rules.
    for table, column, name, conditions in queries:
        out.append(
            "do $$ declare u uuid; begin for u in select id from auth.users loop "
            "execute format($q$insert into parity.seen select %L, " + repr(table) + ", id, 'sync' "
            f"from public.{table} where {column} in ({owner_sql(subqueries[name])}){conditions}$q$, u, u::text); "
            "end loop; end $$;"
        )
    # What the access rules let each user read, run as that user.
    out.append("select set_config('parity.users', coalesce(string_agg(id::text, ' '), ''), false)"
               " from auth.users \\g /dev/null")
    for table in tables:
        out.append(
            "do $$ declare u text; begin "
            "foreach u in array string_to_array(current_setting('parity.users'), ' ') loop "
            "perform set_config('request.jwt.claims', json_build_object('sub', u)::text, true); "
            "set local role authenticated; "
            f"insert into parity.seen select u::uuid, {table!r}, id, 'rules' from public.{table}; "
            "reset role; end loop; end $$;"
        )
    out.append(
        "do $$ declare d record; n int := 0; begin "
        "for d in (select user_id, tbl, id, string_agg(source, '+') as sources from parity.seen "
        "group by user_id, tbl, id having count(distinct source) = 1) loop "
        "raise warning 'parity: user % table % row % only in %', d.user_id, d.tbl, d.id, d.sources; "
        "n := n + 1; end loop; "
        "if n > 0 then raise exception 'FAILED: C2 % rows differ between the sync filter and the access rules', n; "
        "end if; "
        "raise notice 'ok: C2 the sync filter matches the access rules for % users over % rows', "
        "(select count(*) from auth.users), (select count(*) from parity.seen); end $$;"
    )
    out.append("set client_min_messages = warning;")
    out.append("drop schema parity cascade;")
    print("\n".join(out))


if __name__ == "__main__":
    main()
