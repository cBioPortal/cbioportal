# Deploy a Standalone, Isolated cBioPortal

Some cBioPortal instances have to run without any connection to outside services, for example
because they hold sensitive data. This guide sets up cBioPortal v7 with Docker Compose so that none
of its containers, except the nginx server that serves it, can reach the Internet. Users log in
through [Dex](https://dexidp.io/), which runs next to the portal and keeps its own list of users
and passwords. The annotation services that the portal normally calls on the Internet, OncoKB and
Genome Nexus, run next to it as well.

This guide replaces the [v6 version](/legacy/deployment/standalone/README.md). It builds on
[Deploy with Docker](/deployment/docker/README.md), which is worth reading first. Like that guide,
it uses the `cbioportal/cbioportal` image, which contains both the web application and the data
import tools.

## Overview

The portal and the services it uses run in Docker containers on a network with no route to the
outside world. Only `nginx` is also on an ordinary network, so that it can serve the portal at
`http://localhost:8080/`. The services need:

- **Memory:** about 9 GB with a single user, including Genome Nexus with its data. With more use
  they may grow to about 13 GB, which is what the Java heaps and database caches set in
  `docker-compose.yml` allow. While it imports studies, ClickHouse can use up to 4 GB more.
- **Disk space:** 13 GB for the images and the initial databases.
  [Genome Nexus's data](#load-genome-nexuss-data) takes 15 GB more, plus 11 GB while you load it.

## Initial setup

### 1. Download files

Create a directory for the deployment, and run all the commands in this guide inside it. Create
the `study` directory in it now, where you will put the studies to import:

```shell
mkdir study
```

**`VUEs.json`**, the list of variants that Genome Nexus annotates differently from the VEP. Genome
Nexus reads it when it starts, and does not start without it:

```shell
curl -fsSLO https://raw.githubusercontent.com/knowledgesystems/reVUE-data/refs/heads/main/generated/VUEs.json
```

**The OncoKB data:** OncoKB needs a license, and its data is not public. Ask the OncoKB team
(contact@oncokb.org) for the database dumps for `oncokb` and `oncokb-transcript` and for the image
versions that match them, and save the dumps as `oncokb.sql.gz` and `oncokb_transcript.sql.gz`.
This guide uses version 7.3 of the data, `mskcc/oncokb:6.6.5-no-frontend` and
`oncokb/oncokb-transcript:0.9.4`.

If you are not using OncoKB, delete the `oncokb`, `oncokb-database`, `oncokb-transcript` and
`oncokb-transcript-database` services and their volumes from `docker-compose.yml` in the next step.
In `application.properties`, delete `oncokb.public_api.url` and add `show.oncokb=false`.

> [!WARNING]
> Make sure the `study` directory, `VUEs.json`, `oncokb.sql.gz`, `oncokb_transcript.sql.gz` and
> the files of step 2 are in place before you start the portal. If a file or directory that
> `docker-compose.yml` mounts does not exist, Docker creates an empty directory with its name
> instead, owned by root. For a file, the service that reads it then fails; for `study`, you cannot
> write to it without `sudo`. Delete that directory before you try again.

### 2. Create the configuration files

`docker-compose.yml`:

```yaml
# Only nginx is also on an ordinary network; the other services cannot reach anything outside the
# internal one
services:
  # Serves the portal, Dex's login pages and Genome Nexus over plain HTTP, at http://localhost:8080/
  nginx:
    image: nginx:1.30-alpine
    restart: unless-stopped
    ports: [ "8080:80" ]
    networks: [ internal, external ]
    volumes:
    - ./nginx.conf:/etc/nginx/conf.d/default.conf:ro
    # nginx looks up these services' addresses only when it starts, so restart it when they're recreated
    depends_on:
      cbioportal: { condition: service_healthy, restart: true }
      dex: { condition: service_started, restart: true }
      genome-nexus-grch37: { condition: service_started, restart: true }
  # The web application and the import tools (metaImport.py etc.)
  cbioportal:
    image: cbioportal/cbioportal:7.2.9
    restart: unless-stopped
    networks: [ internal ]
    environment:
      # Used by the commands below, and by metaImport.py to rebuild the derived tables after each import
      CLICKHOUSE_HOST: cbioportal-database
      CLICKHOUSE_NATIVE_PORT: 9000
      CLICKHOUSE_DB: cbioportal
      CLICKHOUSE_USER: cbio_user
      CLICKHOUSE_PASSWORD: cbio_password
      # Replaces the image's -Xms2G -Xmx8G; Shenandoah gives unused memory back to the host
      JAVA_OPTS: -Xmx4g -XX:+UseShenandoahGC
    volumes:
    # The import tools read this file too, since it is at $PORTAL_HOME/application.properties
    - ./application.properties:/cbioportal/application.properties:ro
    - ./study:/study:ro
    # Loads the schema and seed data into an empty database, applies any pending migrations, then starts the portal
    command:
    - sh
    - -c
    - |
      set -e
      ch() { clickhouse client --host "$$CLICKHOUSE_HOST" --user "$$CLICKHOUSE_USER" --password "$$CLICKHOUSE_PASSWORD" --database "$$CLICKHOUSE_DB" "$$@"; }
      if [ "$$(ch --query 'EXISTS TABLE info')" = 0 ]; then
        echo "Loading the schema and seed data"
        ch < /cbioportal/db-scripts/clickhouse/init/schema.sql
        gunzip -c /cbioportal/db-scripts/clickhouse/init/seed-*.sql.gz | ch
      fi
      python3 /cbioportal/db-scripts/clickhouse/migrate/migrate_db.py --populate-derived-tables
      exec java $$JAVA_OPTS -cp '/cbioportal-webapp:/cbioportal-webapp/lib/*' org.cbioportal.PortalApplication \
        --spring.config.additional-location=file:/cbioportal/application.properties $$WEBAPP_OPTS
    healthcheck:
      test: curl -f http://localhost:8080/api/health
      interval: 10s
      start_period: 5m
    depends_on:
      cbioportal-database: { condition: service_healthy }
      cbioportal-session: { condition: service_healthy }
  # ClickHouse, the portal's database. 25.8 is the version of the ClickHouse client in the
  # cbioportal image, which loads the schema and imports studies
  cbioportal-database:
    image: clickhouse/clickhouse-server:25.8
    restart: unless-stopped
    networks: [ internal ]
    # Not reachable from outside the Docker host, so the password need not be secret
    environment:
      CLICKHOUSE_DB: cbioportal
      CLICKHOUSE_USER: cbio_user
      CLICKHOUSE_PASSWORD: cbio_password
    volumes:
    - clickhouse-data:/var/lib/clickhouse
    - ./clickhouse.xml:/etc/clickhouse-server/config.d/low-memory.xml:ro
    healthcheck:
      # Uses the container's IP, which ClickHouse only listens on once it has created the database
      test: wget -qO- "http://$$(hostname):8123/ping"
      interval: 10s
      start_period: 5m
  # Stores sessions, virtual studies and other user settings
  cbioportal-session:
    image: cbioportal/session-service:0.6.4
    restart: unless-stopped
    networks: [ internal ]
    environment:
      SPRING_DATA_MONGODB_URI: mongodb://cbioportal-session-database:27017/session_service
      JAVA_OPTS: -Xmx256m
    healthcheck:
      test: curl -f http://localhost:8080/info
      interval: 10s
      start_period: 5m
    depends_on:
      cbioportal-session-database: { condition: service_started }
  cbioportal-session-database:
    image: mongo:4.2
    restart: unless-stopped
    networks: [ internal ]
    # Otherwise MongoDB's cache can grow to half of the host's memory
    command: [ mongod, --wiredTigerCacheSizeGB, "0.25" ]
    volumes:
    - session-data:/data/db
  # Logs users in, with the users and passwords listed in dex.yaml
  dex:
    image: dexidp/dex:v2.46.1
    restart: unless-stopped
    networks: [ internal ]
    command: [ dex, serve, /etc/dex/dex.yaml ]
    volumes:
    - ./dex.yaml:/etc/dex/dex.yaml:ro
  # Genome Nexus for GRCh37, which annotates mutations. Its two databases start out empty; see
  # "Load Genome Nexus's data" in the guide
  genome-nexus-grch37:
    image: genomenexus/gn-spring-boot:2.2.2
    restart: unless-stopped
    networks: [ internal ]
    environment:
      SERVER_PORT: 8888
      MONGODB_URI: mongodb://genome-nexus-grch37-mongo:27017/annotator
      VEP_URL: http://genome-nexus-grch37-vep:8080/vep/human/hgvs/VARIANT
      REVUE_URL: http://genome-nexus-vues/VUEs.json
      # The image starts java directly, so it ignores JAVA_OPTS; with 1 GB, it runs out at startup
      JAVA_TOOL_OPTIONS: -Xmx2g -XX:+UseShenandoahGC
    depends_on:
      genome-nexus-grch37-mongo: { condition: service_started }
      genome-nexus-grch37-vep: { condition: service_started }
      genome-nexus-vues: { condition: service_started }
  genome-nexus-grch37-mongo:
    image: mongo:7.0
    restart: unless-stopped
    networks: [ internal ]
    # Without a small cache, MongoDB may run out of memory
    command: [ mongod, --wiredTigerCacheSizeGB, "0.5" ]
    volumes:
    - genome-nexus-grch37-mongo-data:/data/db
  # The Variant Effect Predictor, using the Ensembl core database in genome-nexus-grch37-vep-mysql
  genome-nexus-grch37-vep:
    image: genomenexus/gn-vep:111-3.1.1-rc1
    restart: unless-stopped
    networks: [ internal ]
    environment:
      MODE: database
      MYSQL_HOST: genome-nexus-grch37-vep-mysql
      MYSQL_PORT: 3306
      MYSQL_USER: root
      MYSQL_PASSWORD: vep
      JAVA_TOOL_OPTIONS: -Xmx512m
    depends_on:
      genome-nexus-grch37-vep-mysql: { condition: service_started }
  genome-nexus-grch37-vep-mysql:
    image: mysql:8.0
    restart: unless-stopped
    networks: [ internal ]
    # The VEP cannot log in with MySQL 8's default authentication over an unencrypted connection.
    # Binary logs, which only replication needs, would take 8 GB more as the Ensembl database loads
    command: [ --max-allowed-packet=1G, --default-authentication-plugin=mysql_native_password, --skip-log-bin ]
    environment:
      MYSQL_ROOT_PASSWORD: vep
      MYSQL_DATABASE: homo_sapiens_core_111_37
    volumes:
    - genome-nexus-grch37-vep-data:/var/lib/mysql
  # Serves the list of variants that Genome Nexus annotates differently from the VEP (reVUE)
  genome-nexus-vues:
    image: nginx:1.30-alpine
    restart: unless-stopped
    networks: [ internal ]
    volumes:
    - ./VUEs.json:/usr/share/nginx/html/VUEs.json:ro
  # A local OncoKB, which the portal uses instead of the public one. The oncokb_transcript.token below
  # is signed with oncokb-transcript's default secret; see the note after this file
  oncokb:
    image: mskcc/oncokb:6.6.5-no-frontend
    restart: unless-stopped
    networks: [ internal ]
    environment:
      # OncoKB runs on Java 8, which has no Shenandoah
      JAVA_OPTS: >-
        -Xmx1g
        -Djdbc.driverClassName=com.mysql.jdbc.Driver
        -Djdbc.url=jdbc:mysql://oncokb-database:3306/oncokb?useUnicode=yes&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true
        -Djdbc.username=oncokb
        -Djdbc.password=oncokb
        -Doncokb_transcript.url=http://oncokb-transcript:9090
        -Doncokb_transcript.token=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiYXV0aCI6IlJPTEVfQURNSU4iLCJpYXQiOjE1MTYyMzkwMjJ9.XHIcA76cAnkgEIeJhyK9hyOrTsQhP3B5aUkVa4fkO6s
        -Dgenome_nexus.grch37.url=http://genome-nexus-grch37:8888
    healthcheck:
      test: curl -f http://localhost:8080/api/v1/info
      interval: 10s
      start_period: 10m
    depends_on:
      oncokb-database: { condition: service_healthy }
      oncokb-transcript: { condition: service_healthy }
  oncokb-database:
    image: mysql:8.0
    restart: unless-stopped
    networks: [ internal ]
    environment:
      MYSQL_DATABASE: oncokb
      MYSQL_USER: oncokb
      MYSQL_PASSWORD: oncokb
      MYSQL_RANDOM_ROOT_PASSWORD: "yes"
    volumes:
    - oncokb-data:/var/lib/mysql
    - ./oncokb.sql.gz:/docker-entrypoint-initdb.d/oncokb.sql.gz:ro
    healthcheck:
      # TCP stays off until the data has been loaded
      test: mysqladmin ping --host=127.0.0.1
      interval: 10s
      start_period: 30m
  oncokb-transcript:
    image: oncokb/oncokb-transcript:0.9.4
    restart: unless-stopped
    networks: [ internal ]
    environment:
      SPRING_PROFILES_ACTIVE: prod,no-liquibase
      APPLICATION_REDIS_ENABLED: "false"
      SPRING_DATASOURCE_URL: jdbc:mysql://oncokb-transcript-database:3306/oncokb_transcript?useUnicode=yes&characterEncoding=UTF-8&useSSL=false&allowPublicKeyRetrieval=true
      SPRING_DATASOURCE_USERNAME: oncokb
      SPRING_DATASOURCE_PASSWORD: oncokb
      JAVA_OPTS: -Xmx512m
    healthcheck:
      # Without a token the answer is 401, which still shows that it is up
      test: curl http://localhost:9090/api/account
      interval: 10s
      start_period: 10m
    depends_on:
      oncokb-transcript-database: { condition: service_healthy }
  oncokb-transcript-database:
    image: mysql:8.0
    restart: unless-stopped
    networks: [ internal ]
    environment:
      MYSQL_DATABASE: oncokb_transcript
      MYSQL_USER: oncokb
      MYSQL_PASSWORD: oncokb
      MYSQL_RANDOM_ROOT_PASSWORD: "yes"
    volumes:
    - oncokb-transcript-data:/var/lib/mysql
    - ./oncokb_transcript.sql.gz:/docker-entrypoint-initdb.d/oncokb_transcript.sql.gz:ro
    healthcheck:
      test: mysqladmin ping --host=127.0.0.1
      interval: 10s
      start_period: 30m
networks:
  # Containers only on this network cannot reach anything outside of it
  internal:
    internal: true
  external: {}
volumes:
  clickhouse-data: {}
  session-data: {}
  genome-nexus-grch37-mongo-data: {}
  genome-nexus-grch37-vep-data: {}
  oncokb-data: {}
  oncokb-transcript-data: {}
```

The `oncokb` service is configured through `JAVA_OPTS` rather than plain environment variables,
because it reads most of its settings only from Java system properties. The browser never talks to
OncoKB directly: it sends its OncoKB requests to the portal, which forwards them to
`oncokb.public_api.url`, so no OncoKB token is needed.

OncoKB uses `oncokb_transcript.token` to log in to `oncokb-transcript`. The token comes from
[OncoKB's example deployment](https://github.com/oncokb/oncokb/blob/master/docker-compose.yml): it is
an administrator's token that never expires, signed with the default secret built into the
`oncokb/oncokb-transcript` image, so `oncokb-transcript` accepts it without any configuration.
Anyone who knows that public secret can make such tokens, which is acceptable here because
`oncokb-transcript` is not reachable from outside the Docker host.

`application.properties`:

```properties
# Only the settings that differ from the defaults built into the image; see
# https://docs.cbioportal.org/deployment/customization/application.properties-reference/

# Database (the import tools read only this file, so the driver has to be here too)
spring.datasource.url=jdbc:ch://cbioportal-database:8123/cbioportal
spring.datasource.username=cbio_user
spring.datasource.password=cbio_password
spring.datasource.driver-class-name=com.clickhouse.jdbc.ClickHouseDriver
session.service.url=http://cbioportal-session:8080/api/sessions/cbioportal/

# Log in through Dex; access to studies comes from the users and authorities tables
authenticate=oauth2
authorization=true
spring.security.oauth2.client.registration.dex.client-id=cbioportal
# Must match the secret in dex.yaml
spring.security.oauth2.client.registration.dex.client-secret=change-me
spring.security.oauth2.client.registration.dex.authorization-grant-type=authorization_code
spring.security.oauth2.client.registration.dex.redirect-uri={baseUrl}/login/oauth2/code/dex
spring.security.oauth2.client.registration.dex.scope=openid,email
# The browser reaches Dex through nginx, and the portal reaches it directly
spring.security.oauth2.client.provider.dex.authorization-uri=/dex/auth
spring.security.oauth2.client.provider.dex.token-uri=http://dex:5556/dex/token
spring.security.oauth2.client.provider.dex.jwk-set-uri=http://dex:5556/dex/keys
spring.security.oauth2.client.provider.dex.user-name-attribute=email

# Annotation services running next to the portal
oncokb.public_api.url=http://oncokb:8080/api/v1
genomenexus.url=/genome-nexus/grch37
genomenexus.url.grch38=/genome-nexus/grch38

# Keep browsers from contacting services outside the network
show.civic=false
study_download_url=
# The Pathways tab sends the query's genes to NDEx, even with show.ndex=false
disabled_tabs=pathways
```

See the [application.properties reference](/deployment/customization/application.properties-Reference.md)
for everything else you can set.

`clickhouse.xml`, which keeps ClickHouse from taking memory that the other services need:

```xml
<clickhouse>
  <!-- The defaults are 90% of the host's memory, and 5 GB for each cache. Importing large
       studies may need more than 4 GB -->
  <max_server_memory_usage>4294967296</max_server_memory_usage>
  <mark_cache_size>268435456</mark_cache_size>
  <index_mark_cache_size>67108864</index_mark_cache_size>
</clickhouse>
```

`nginx.conf`:

```nginx
# The browser calls Genome Nexus at both /genome-nexus/... and /proxy/genome-nexus/...
map $request_uri $genome_nexus_path {
  ~^(/proxy)?/genome-nexus/grch3[78](?<rest>/.*)$ $rest;
}
# Lets proxy_pass below use $genome_nexus_path without looking up Genome Nexus for each request
upstream genome-nexus-grch37 {
  server genome-nexus-grch37:8888;
}

server {
  listen 80;
  # Some queries are slow, and some requests are large
  proxy_read_timeout 20m;
  client_max_body_size 0;

  location / {
    proxy_pass http://cbioportal:8080;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
  }

  # Dex's login pages
  location /dex/ {
    proxy_pass http://dex:5556;
    proxy_set_header Host $http_host;
  }

  location ~ ^(/proxy)?/genome-nexus/grch37/ {
    proxy_pass http://genome-nexus-grch37$genome_nexus_path;
  }

  # GRCh38 is not set up; see "Add Genome Nexus for GRCh38" in the guide
  location ~ ^(/proxy)?/genome-nexus/grch38/ {
    return 503;
  }
}
```

The browser calls Genome Nexus directly for most of what the mutation tables and the Mutations tab
show, at the `genomenexus.url` and `genomenexus.url.grch38` paths on the portal's own address. Some
parts of the frontend use those paths as they are and others put `/proxy` in front of them, so
nginx answers both. It answers requests for GRCh38 with an error until you
[add GRCh38](#add-genome-nexus-for-grch38). OncoKB calls `genome-nexus-grch37` directly.

`dex.yaml`:

```yaml
# The browser reaches Dex at /dex/ through nginx, so the hostname here is only used inside tokens
issuer: http://dex:5556/dex
storage:
  type: memory
web:
  http: 0.0.0.0:5556
oauth2:
  skipApprovalScreen: true
staticClients:
- id: cbioportal
  name: cBioPortal
  # NOTE: CHANGE THIS before using it in production!
  # Must match the client-secret in application.properties
  secret: change-me
  # The portal's address as users' browsers see it; see the note below
  redirectURIs: [ "http://localhost:8080/login/oauth2/code/dex" ]
# Users log in with the email address and password listed here
enablePasswordDB: true
# The example user that this guide logs in as; see "Change or add users" in the guide
staticPasswords:
- email: jane.doe@example.org
  hash: "$2y$10$KXphvGqg/3.cGgk3xGNpaudiLCF01D5E8fHioXBhNRD8qVj4Q2alO"
  username: jane.doe
  userID: jane.doe
```

This guide logs in as the example user, `jane.doe@example.org` with the password `change-me`.

Dex only sends users back to the addresses listed in `redirectURIs`. If users reach the portal at
any address other than `http://localhost:8080/`, such as the server's hostname or another port,
change the entry to match it, for example
`http://cbioportal.example.org:8080/login/oauth2/code/dex`. Otherwise Dex refuses to log them in,
with "Unregistered redirect_uri".

### 3. Start the portal

```shell
docker compose up -d --wait
```

`--wait` makes the command return once every service has started, and those with health checks are
healthy. The first start loads the seed data into ClickHouse and the OncoKB data into MySQL, which
may take a few minutes. If it is interrupted while doing that, run
`docker compose down -v` to start again from empty databases. If the command fails,
`docker compose ps` and `docker compose logs <service>` show what went wrong.

The portal only lets in users listed in its `users` table, so add the example user to it, and grant
them every study:

```shell
docker compose exec -T cbioportal-database sh -c 'clickhouse client --user cbio_user --password "$CLICKHOUSE_PASSWORD" --database cbioportal' <<'EOF'
INSERT INTO users (email, name, enabled) VALUES ('jane.doe@example.org', 'Jane Doe', 1);
INSERT INTO authorities (email, authority) VALUES ('jane.doe@example.org', 'cbioportal:ALL');
EOF
```

Then open `http://localhost:8080/`, which sends you to Dex, and log in as `jane.doe@example.org`
with the password `change-me`.

## Optional next steps

### Load Genome Nexus's data

Until you do this, Genome Nexus has empty databases and cannot annotate anything. These commands
load the data into the running services, replacing whatever is there:

```shell
# Without a small cache, the importer's MongoDB may run out of memory
docker run --rm --entrypoint bash genomenexus/gn-mongo:1.5 -c 'mongod --wiredTigerCacheSizeGB 0.5 --fork --logpath /tmp/mongod.log >&2 && bash /docker-entrypoint-initdb.d/import_mongo.sh >&2 && mongodump --db annotator --archive' |
  docker compose exec -T genome-nexus-grch37-mongo mongorestore --archive --drop
# If the download stops, run the same command again to continue it
curl -fLO -C - --retry 10 --speed-limit 100000 --speed-time 60 https://genome-nexus-vep111-data.s3.us-east-1.amazonaws.com/homo_sapiens_core_111_37.sql
docker compose exec -T genome-nexus-grch37-vep-mysql mysql -uroot -pvep homo_sapiens_core_111_37 < homo_sapiens_core_111_37.sql
rm homo_sapiens_core_111_37.sql
docker compose restart genome-nexus-grch37
```

The first command runs Genome Nexus's importer, `genomenexus/gn-mongo:1.5`, in a container outside
the project's networks, because it downloads ClinVar from
`genome-nexus-static-data.s3.us-east-1.amazonaws.com`. The importer loads its data into a MongoDB
of its own, which `mongodump` then copies into `genome-nexus-grch37-mongo`. The next commands
download the VEP's Ensembl database (11 GB) and load it into MySQL, which can take hours. The
restart clears Genome Nexus's caches.

The VEP can also add PolyPhen, SIFT and AlphaMissense predictions, with extra data files; see the
[Genome Nexus VEP repository](https://github.com/genome-nexus/genome-nexus-vep).

### Change or add users

Each user has to be in two places: in Dex, which checks their password, and in the portal's
database, which says which studies they can see.

**In Dex**, each user is an entry under `staticPasswords` in `dex.yaml`, with a unique `email`,
`username` and `userID`. The `hash` is a bcrypt hash of the user's password, which
`mkpasswd -m bcrypt -R 10` makes (on Debian and Ubuntu, `mkpasswd` is in the `whois` package).
Without `-R 10`, `mkpasswd` uses a lower cost than the 10 that bcrypt normally uses. To change the
example user's password, replace their `hash`; to add users, add entries. Then run
`docker compose restart dex`.

**In the portal:** with `authorization=true`, the portal only lets in users listed in its `users`
table, and shows them only the studies granted to them in its `authorities` table (see
[User Authorization](/deployment/authorization-and-authentication/User-Authorization.md)). Add each
new user with the command from [step 3](#3-start-the-portal), with their email address as in
`dex.yaml`. To remove a user, or to take away the example user if you replaced them, run it with
statements like these instead:

```sql
DELETE FROM authorities WHERE email = 'jane.doe@example.org';
DELETE FROM users WHERE email = 'jane.doe@example.org';
```

`cbioportal:ALL` grants every study. To grant a single study, use `cbioportal:` followed by the
study's ID, such as `cbioportal:acyc_mskcc_2013`. Changes take effect the next time the user logs
in: users who are logged in keep their access until they sign out, or until the portal restarts.

Users who log in to Dex but are not in the `users` table end up back on the portal's login page,
which tells them to contact `cbioportal-access@cbio.mskcc.org`. Set `skin.login.contact_html` in
`application.properties` to say whom to contact instead.

### Import an example study

[Adenoid Cystic Carcinoma (MSK, Nat Genet 2013)](https://www.cbioportal.org/study/summary?id=acyc_mskcc_2013)
is a small study (60 samples) with mutations and MYB-NFIB fusions that OncoKB knows, so it shows
whether OncoKB and Genome Nexus are working. Download it from the
[datasets page](https://www.cbioportal.org/datasets), and unpack it in the `study` directory:

```shell
curl -fLO https://datahub.assets.cbioportal.org/acyc_mskcc_2013.tar.gz
tar -xzf acyc_mskcc_2013.tar.gz -C study
```

Then import the study, and restart the portal:

```shell
docker compose exec cbioportal dumpPortalInfo.pl /tmp/portalinfo
docker compose exec cbioportal metaImport.py -p /tmp/portalinfo -s /study/acyc_mskcc_2013 -o
docker compose restart cbioportal
```

Once you have logged in again:

- The patient page of `ACYC-MSKCC_000609`
  (`http://localhost:8080/patient?studyId=acyc_mskcc_2013&caseId=ACYC-MSKCC_000609`)
  lists an FBXW7 R465H mutation, and that of `ACYC-MSKCC_007097` an IDH1 R132H mutation. Both
  have a MYB-NFIB fusion. Pointing at the OncoKB icon next to each shows OncoKB's annotation.
- If you have [loaded Genome Nexus's data](#load-genome-nexuss-data), mutations also get
  its annotations, such as hotspots. Without the data, they simply have none.

### Add Genome Nexus for GRCh38

For studies with `reference_genome: hg38`, add Genome Nexus for GRCh38 alongside the GRCh37 one:

1. In `docker-compose.yml`, copy the four `genome-nexus-grch37...` services and their two volumes,
   with `grch38` instead of `grch37` everywhere in the copies. Then change the VEP's image to
   `genomenexus/gn-vep:112-3.1.1` and its database's `MYSQL_DATABASE` to
   `homo_sapiens_core_112_38`.
2. Load the data with the commands of [Load Genome Nexus's data](#load-genome-nexuss-data), with
   `grch38` instead of `grch37` in the service names, the
   `genomenexus/gn-mongo:1.5-grch38-ensembl95` image, and the database `homo_sapiens_core_112_38`
   from
   `https://genome-nexus-vep112-data.s3.us-east-1.amazonaws.com/homo_sapiens_core_112_38.sql.zip`
   (2.9 GB), which has to be unzipped before it is passed to `mysql`.
3. Add `-Dgenome_nexus.grch38.url=http://genome-nexus-grch38:8888` to the `JAVA_OPTS` of `oncokb`.
4. In `nginx.conf`, add an `upstream genome-nexus-grch38` block like the one for GRCh37, and
   replace `return 503;` for GRCh38 with `proxy_pass http://genome-nexus-grch38$genome_nexus_path;`.
   In `docker-compose.yml`, add `genome-nexus-grch38` to the `depends_on` of `nginx`.

`genomenexus.url.grch38` in `application.properties` already points at `/genome-nexus/grch38`.

### Use your own identity provider

Instead of Dex, the portal can use your organization's own OpenID Connect or SAML provider (see
[Authenticating Users via SAML](/deployment/authorization-and-authentication/Authenticating-Users-via-SAML.md),
the SAML settings in the [security properties reference](/deployment/customization/security.properties-Reference.md#saml-configuration)
and, for OpenID Connect,
[Authenticating and Authorizing Users via Keycloak](/deployment/authorization-and-authentication/Authenticating-and-Authorizing-Users-via-keycloak.md)).
With OpenID Connect, the portal has to reach the provider itself, to fetch its configuration and
keys and to exchange login codes for tokens, which it cannot do from the internal network. With
SAML, the login requests and responses pass through the browser, so the portal only contacts the
provider if `assertingparty.metadata-uri` is a URL, to fetch the provider's metadata when it starts.
Download the metadata and point `metadata-uri` at the file (`file:/...`) instead, and the portal
needs no access to the provider; download it again when the provider changes its certificates.

One way to allow that without giving the portal Internet access is an egress proxy: another nginx
container, on both networks, whose `stream` configuration reads the hostname that each incoming TLS
connection asks for (`ssl_preread on`) and passes the connection on only if it is the provider's.
A `links` entry such as `egress-proxy:login.example.org` in the `cbioportal` service makes the
provider's hostname resolve to the proxy inside the portal's container. The TLS connection still
runs from the portal to the provider, so the portal checks the provider's certificate as usual, and
the proxy cannot see the traffic.

## Securing a production deployment

### Change the password and the client secret

Before anyone else can reach the portal, change the example user's password or replace the user
as described in [Change or add users](#change-or-add-users), and replace the client secret
`change-me` with the same random string in both `dex.yaml` and `application.properties`. The
database passwords in `docker-compose.yml` need not be secret, because the databases are not
reachable from outside the Docker host.

### Use HTTPS

Over plain HTTP, anyone who can see the network traffic between users and the server can read
users' passwords, their session cookies and the data that the portal shows them. To serve the
portal over HTTPS instead, put a certificate and its key for the server's hostname, such as
`cbioportal.example.org`, in `tls.crt` and `tls.key`, and change:

- In `docker-compose.yml`, the `nginx` service's `ports` to `[ "443:443" ]`, and add to its
  `volumes`:
  ```yaml
  - ./tls.crt:/etc/nginx/tls.crt:ro
  - ./tls.key:/etc/nginx/tls.key:ro
  ```
- In `nginx.conf`, replace `listen 80;` with:
  ```nginx
  listen 443 ssl;
  ssl_certificate /etc/nginx/tls.crt;
  ssl_certificate_key /etc/nginx/tls.key;
  ```
  and add `proxy_set_header X-Forwarded-Proto https;` to `location /`.
- In `application.properties`, add `server.forward-headers-strategy=native`, so that the portal
  uses `X-Forwarded-Proto` when it builds its own address, such as the one it sends Dex to return
  to. The portal then also marks its session cookies as `Secure`.
- In `dex.yaml`, change `redirectURIs` to `https://cbioportal.example.org/login/oauth2/code/dex`.

Then run `docker compose up -d` and `docker compose restart cbioportal dex`. To publish HTTPS on a
port other than 443, also add `proxy_set_header X-Forwarded-Port <port>;` to `location /`, and put
the port in `redirectURIs`.

## Appendix: remaining requests to outside resources

### Requests from the services

Some services try to contact outside hosts. On the internal network, these requests fail at once,
with an `UnknownHostException` in the service's log:

| Service | Host | What happens |
|---|---|---|
| `genome-nexus-grch37` | `myvariant.info` | The gnomAD and dbSNP columns of the mutation tables, which are hidden by default, stay empty |
| `genome-nexus-grch37` | `files.rcsb.org` | "View 3D Structure" shows no titles or organisms for protein structures |
| `oncokb` | `grch38.genomenexus.org` | OncoKB cannot annotate GRCh38 genomic positions until you [add Genome Nexus for GRCh38](#add-genome-nexus-for-grch38). The portal only asks OncoKB about protein changes, so this only matters to other users of OncoKB's API |

`metaImport.py`'s `-oncokb` option always uses the public OncoKB, so it does not work here.

### Requests from users' browsers

The portal's frontend runs in users' browsers, which may contact outside hosts even though the
servers cannot.

**Requests that the portal makes itself**, by fetching data, loading files or showing outside pages
inside its own: users' browsers need to reach `cdnjs.cloudflare.com`, which serves some of the
icons on the portal's pages. `show.civic` and `study_download_url` in `application.properties`
turn off CIViC and the Datahub. `disabled_tabs=pathways` hides the Pathways tab, which sends the
query's genes to NDEx, and with it PathwayMapper; a link straight to the tab still opens it. These
remain:

| Host | When | What happens if the browser cannot reach it |
|---|---|---|
| `mygene.info`, `rest.uniprot.org` | Mutations tab | The gene's UniProt ID is missing above the mutation diagram |
| `www.ebi.ac.uk` | Mutations tab, once Genome Nexus has its data | The mutation diagram has no protein features (such as topology) from UniProt |
| `grch37.rest.ensembl.org`, `rest.ensembl.org` | The Exon track of the mutation diagram, which is off by default | The exons' links to the IGV web app do not include their positions |
| `g2s.genomenexus.org`, `alphafold.ebi.ac.uk`, `models.rcsb.org`, `files.rcsb.org` | "View 3D Structure" on the Mutations tab | No protein structures to show |
| `igv.org`, `s3.amazonaws.com` | Patient pages and the CN Segments tab, for the genome browser | The genome browser cannot load the reference genome |
| `api.digitalslidearchive.org` | Patient pages, for patient IDs containing `TCGA` | No Tissue Image tab. The request includes the patient ID |
| `raw.githubusercontent.com` | Patient pages, in studies whose ID contains `tcga` | No Pathology Report tab. The request includes the patient ID |
| `eutils.ncbi.nlm.nih.gov` | Lists of references, such as in OncoKB's annotations | Only the PubMed IDs of the references are shown, not their titles |
| `frontend.cbioportal.org` | Downloading a chart as PDF | The PDF does not embed its font |
| `docs.google.com` | Opening a PDF in a study's or patient's resources | The PDF is not shown. Google receives the PDF's address |

A `Content-Security-Policy` header from nginx, such as `connect-src 'self'`, can make browsers
refuse many of these requests regardless of this list, but may also break parts of the portal.

**Links to outside pages** only matter if users follow them: for example the Web API, R/MATLAB,
Tutorials, FAQ, News and About entries in the header, which the `skin.show_*_tab` properties hide,
the help for the query language, and the links to OncoKB, ClinVar and other databases in the
mutation tables. One link also sends data: "Jupyter Notebook" in the Oncoprint's download menu
opens `cbio-jupyter.netlify.app` and sends it the query's mutations.
