#!/usr/bin/env bash
# =====================================================================
# lancer.sh : construit et démarre les deux versions de l'application sur la base commune.
#
#   bash lancer.sh            demande le mot de passe de la base, construit les deux versions, les démarre :
#                               J2EE         http://localhost:8080/j2e_assurance/   (Tomcat 10.1)
#                               Spring Boot  http://127.0.0.1:8085/j2e_assurance/   (Tomcat embarqué)
#   bash lancer.sh arreter    arrête les deux versions
#
# Prérequis : JDK 21, Maven 3.9 et, pour la version J2EE, Tomcat 10.1. Le script lit la variable
# CATALINA_HOME, sinon il cherche un dossier apache-tomcat-10.1* aux endroits habituels. Sans Tomcat, seule la
# version Spring Boot démarre.
#
# Le mot de passe n'est écrit dans aucun fichier : il est donné aux deux applications par la variable
# d'environnement SUPABASE_DB_PASSWORD. Si elle existe déjà, le script ne demande rien.
# Tout ce que le script crée (instance Tomcat, journaux, pièces justificatives des sinistres) est rangé dans
# les dossiers target/, que Git ignore : aucun fichier du dépôt
# n'est modifié (git status reste vide).
#
# À lancer dans Git Bash sous Windows, ou dans un terminal sous Linux et macOS.
# =====================================================================
set -euo pipefail
cd "$(dirname "$0")"
RACINE="$(pwd)"
BASE_TOMCAT="$RACINE/target/tomcat"
JOURNAL_SPRING="$RACINE/spring-boot/target/spring.log"
PID_SPRING="$RACINE/spring-boot/target/spring.pid"
URL_J2EE="http://localhost:8080/j2e_assurance/connexion"
URL_SPRING="http://127.0.0.1:8085/j2e_assurance/connexion"

case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) WINDOWS=oui ;;
  *) WINDOWS=non ;;
esac

echec() { echo "ECHEC : $*" >&2; exit 1; }

# Dossier d'installation de Tomcat 10.1, ou rien s'il est introuvable.
trouver_tomcat() {
  if [ -n "${CATALINA_HOME:-}" ]; then
    if [ "$WINDOWS" = oui ]; then cygpath -u "$CATALINA_HOME"; else echo "$CATALINA_HOME"; fi
    return
  fi
  ls -d "$HOME"/apache-tomcat-10.1* /c/apache-tomcat-10.1* /c/outils/apache-tomcat-10.1* \
        /opt/apache-tomcat-10.1* /usr/local/apache-tomcat-10.1* 2>/dev/null | head -n 1 || true
}

# Lance catalina (start ou stop) sur l'instance du projet : la configuration de Tomcat est copiée dans
# target/tomcat, pour ne rien changer dans le dossier d'installation et ne pas lire ses réglages.
catalina() {
  local tomcat="$1" action="$2"
  if [ "$WINDOWS" = oui ]; then
    (cd "$tomcat/bin" && CATALINA_HOME="$(cygpath -w "$tomcat")" CATALINA_BASE="$(cygpath -w "$BASE_TOMCAT")" \
        cmd //c "$(cygpath -w "$tomcat/bin/catalina.bat")" "$action" > /dev/null 2>&1) || true
  else
    CATALINA_HOME="$tomcat" CATALINA_BASE="$BASE_TOMCAT" "$tomcat/bin/catalina.sh" "$action" > /dev/null 2>&1 || true
  fi
}

# Attend qu'une page réponde 200 (2 minutes au plus).
attendre() {
  local url="$1" i
  for i in $(seq 1 60); do
    if [ "$(curl -s -o /dev/null -w '%{http_code}' "$url" 2>/dev/null || true)" = "200" ]; then return 0; fi
    sleep 2
  done
  return 1
}

arreter() {
  local tomcat pid
  tomcat="$(trouver_tomcat)"
  if [ -n "$tomcat" ] && [ -d "$BASE_TOMCAT/conf" ]; then
    catalina "$tomcat" stop
  fi
  if [ -f "$PID_SPRING" ]; then
    if [ "$WINDOWS" = oui ]; then
      # Sous Windows, le processus de la version Spring Boot est retrouvé par son port.
      pid="$(netstat -ano | awk '$1 == "TCP" && $2 ~ /:8085$/ && $3 ~ /:0$/ { print $5; exit }')"
      if [ -n "$pid" ]; then taskkill //F //PID "$pid" > /dev/null 2>&1 || true; fi
    else
      kill "$(cat "$PID_SPRING")" 2>/dev/null || true
    fi
  fi
  rm -f "$PID_SPRING"
}

command -v java > /dev/null || echec "java introuvable (JDK 21 attendu)"
command -v mvn > /dev/null || echec "mvn introuvable (Maven 3.9 attendu)"
if [ -z "${JAVA_HOME:-}" ]; then
  # Tomcat a besoin de JAVA_HOME : on le déduit du java trouvé dans le PATH.
  JAVA_HOME="$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p' | tr -d '\r')"
  export JAVA_HOME
fi

if [ "${1:-}" = "arreter" ]; then
  arreter
  echo "Les deux versions sont arrêtées."
  exit 0
fi
[ -z "${1:-}" ] || echec "usage : bash lancer.sh [arreter]"

if [ -z "${SUPABASE_DB_PASSWORD:-}" ]; then
  echo "Mot de passe de la base (rien ne s'affiche pendant la frappe, c'est normal), puis Entrée :"
  read -r -s SUPABASE_DB_PASSWORD
  # Un collage dans Git Bash peut entourer le texte de codes invisibles : on les retire.
  SUPABASE_DB_PASSWORD="${SUPABASE_DB_PASSWORD#$'\e[200~'}"
  SUPABASE_DB_PASSWORD="${SUPABASE_DB_PASSWORD%$'\e[201~'}"
fi
[ -n "$SUPABASE_DB_PASSWORD" ] || echec "mot de passe vide"
export SUPABASE_DB_PASSWORD
echo "Base : ${SUPABASE_DB_URL:-base commune Supabase (adresse par défaut du code)}"

# Les pièces justificatives des sinistres sont des fichiers, rangés hors de la base : on donne le même
# dossier aux deux versions, pour qu'une pièce déposée dans l'une s'ouvre dans l'autre.
if [ -z "${ASSURANCE_DOSSIER_PIECES:-}" ]; then
  mkdir -p "$RACINE/target/pieces"
  if [ "$WINDOWS" = oui ]; then
    ASSURANCE_DOSSIER_PIECES="$(cygpath -m "$RACINE/target/pieces")"
  else
    ASSURANCE_DOSSIER_PIECES="$RACINE/target/pieces"
  fi
  export ASSURANCE_DOSSIER_PIECES
fi

arreter

echo "Construction de la version J2EE..."
mvn -q -DskipTests package
echo "Construction de la version Spring Boot..."
mvn -q -f spring-boot/pom.xml -DskipTests package

TOMCAT="$(trouver_tomcat)"
if [ -n "$TOMCAT" ] && [ -d "$TOMCAT/conf" ]; then
  rm -rf "$BASE_TOMCAT"
  mkdir -p "$BASE_TOMCAT/bin" "$BASE_TOMCAT/logs" "$BASE_TOMCAT/temp" "$BASE_TOMCAT/webapps" "$BASE_TOMCAT/work"
  cp -r "$TOMCAT/conf" "$BASE_TOMCAT/conf"
  : > "$BASE_TOMCAT/bin/setenv.bat"
  : > "$BASE_TOMCAT/bin/setenv.sh"
  cp target/j2e_assurance.war "$BASE_TOMCAT/webapps/"
  catalina "$TOMCAT" start
  J2EE=oui
else
  echo "Tomcat 10.1 introuvable (variable CATALINA_HOME) : la version J2EE n'est pas démarrée."
  J2EE=non
fi

nohup java -jar spring-boot/target/j2e_assurance_spring.jar > "$JOURNAL_SPRING" 2>&1 &
echo $! > "$PID_SPRING"

echo "Démarrage en cours..."
if [ "$J2EE" = oui ]; then
  if attendre "$URL_J2EE"; then
    echo "Version J2EE prête         : http://localhost:8080/j2e_assurance/"
  else
    echo "La version J2EE ne répond pas : voir les journaux dans target/tomcat/logs/"
  fi
fi
if attendre "$URL_SPRING"; then
  echo "Version Spring Boot prête  : http://127.0.0.1:8085/j2e_assurance/"
else
  echo "La version Spring Boot ne répond pas. Fin de son journal (spring-boot/target/spring.log) :"
  tail -n 15 "$JOURNAL_SPRING" || true
fi
echo "Pour arrêter : bash lancer.sh arreter"
