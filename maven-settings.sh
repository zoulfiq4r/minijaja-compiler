#!/bin/bash
set -e
umask 077

# Ensure the .m2 folder exists
mkdir -p /root/.m2

xml_escape() {
  printf '%s' "$1" | sed -e 's/\&/\&amp;/g' -e 's/</\&lt;/g' -e 's/>/\&gt;/g' \
    -e 's/"/\&quot;/g' -e "s/'/\&apos;/g"
}

# Keep credentials in pairs. Explicit Nexus credentials take precedence.
if [[ -z "${NEXUS_USER:-}" && -z "${NEXUS_PASS:-}" ]]; then
  NEXUS_USER=${MAVEN_ENT_USERNAME:-}
  NEXUS_PASS=${MAVEN_ENT_PASSWORD:-}
fi
if [[ "${CI_JOB_STAGE:-}" == deploy && ( -z "${NEXUS_USER:-}" || -z "${NEXUS_PASS:-}" ) ]]; then
  echo "Deployment requires MAVEN_ENT_USERNAME and MAVEN_ENT_PASSWORD or NEXUS_USER and NEXUS_PASS." >&2
  exit 1
fi
nexus_user_xml=$(xml_escape "${NEXUS_USER:-}")
nexus_pass_xml=$(xml_escape "${NEXUS_PASS:-}")

# Create the settings.xml file from a template
cat <<EOF > /root/.m2/settings.xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0 http://maven.apache.org/xsd/settings-1.0.0.xsd">
  <servers>
    <server>
      <id>nexus-deptinfo</id>
      <username>${nexus_user_xml}</username>
      <password>${nexus_pass_xml}</password>
    </server>
    <server>
      <id>nexus-deptinfo-snapshots</id>
      <username>${nexus_user_xml}</username>
      <password>${nexus_pass_xml}</password>
    </server>
  </servers>

  <pluginGroups>
    <pluginGroup>org.sonarsource.scanner.maven</pluginGroup>
  </pluginGroups>

  <profiles>
    <profile>
      <id>nexus-deptinfo-snapshots</id>
      <activation>
        <activeByDefault>true</activeByDefault>
      </activation>
      <repositories>
        <repository>
          <id>nexus-deptinfo-snapshots</id>
          <url>https://disc.univ-fcomte.fr/cr700-nexus/content/groups/public</url>
          <releases>
            <enabled>true</enabled>
          </releases>
          <snapshots>
            <enabled>true</enabled>
          </snapshots>
        </repository>
      </repositories>
    </profile>
    <profile>
      <id>sonar</id>
      <activation>
        <activeByDefault>true</activeByDefault>
      </activation>
      <properties>
        <sonar.host.url>https://disc.univ-fcomte.fr/cr700-sonarqube</sonar.host.url>
      </properties>
    </profile>
  </profiles>
</settings>
EOF
chmod 600 /root/.m2/settings.xml

# Create the settings-security.xml file from a template
cat <<EOF > /root/.m2/settings-security.xml
<settingsSecurity>
  <master>${MAVEN_MASTER_PASSWORD}</master>
</settingsSecurity>
EOF
chmod 600 /root/.m2/settings-security.xml
