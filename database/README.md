# MobileHub database

MySQL 8 is supported through the `mysql` Spring profile. H2 is the default local database; automated tests use isolated H2. Do not commit database files, credentials or real customer data.

## Local MySQL setup

1. Run `mysql-init.sql` as an authorized administrator. Create a dedicated local account using a private password and grant privileges only on `mobilehub_qa.*` as needed for Hibernate schema creation and application operations. Do not use root for the application.
2. In PowerShell at the repository root:

```powershell
$env:MOBILEHUB_DB_URL = 'jdbc:mysql://127.0.0.1:3306/mobilehub_qa'
$env:MOBILEHUB_DB_USER = Read-Host 'MySQL user'
$env:MOBILEHUB_DB_PASSWORD = Read-Host 'MySQL password'
$env:MOBILEHUB_MANAGER_PASSWORD = Read-Host 'Demo manager password (8+ characters)'
$env:MOBILEHUB_STAFF_PASSWORD = Read-Host 'Demo staff password (8+ characters)'
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql,demo'
```

The current MySQL profile uses Hibernate `ddl-auto=update`; Salespoint and application entities define the schema. Use a dedicated QA database, not production. Demo accounts are initialized only when absent. Password input above is local and visible while typing; do not share terminal output or commit credentials.

## Schema evidence

After initializing the QA database, export its actual schema (no rows) using MySQL 8 tools. From PowerShell:

```powershell
$dump = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe'
& $dump -h 127.0.0.1 -u mobilehub_qa -p --no-data --no-tablespaces --skip-lock-tables --result-file=database/schema.sql mobilehub_qa
```

Review the export for sensitive metadata before committing. Reverse-engineer the verified schema in MySQL Workbench for the physical ERD. The physical schema was exported from MySQL 8.0.46
and contains 17 tables.

- [SQL schema](schema.sql)
- [Physical ERD](erd.svg)

The schema is a QA database snapshot.
Final integrated MySQL acceptance remains pending.

## Demo data

Use the application UI rather than inserting directly into Salespoint tables. See [demo scenario](seed-demo.md). Final integrated MySQL acceptance remains pending.
