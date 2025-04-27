#!/bin/bash

# Nettoyage
echo ">> Nettoyage de out/ ..."
rm -rf out
mkdir out

# Compilation
echo ">> Compilation ..."
javac -cp "libs/opencsv-5.7.1.jar:libs/commons-lang3-3.12.0.jar:src" -d out src/TransportNetwork.java

if [ $? -eq 0 ]; then
    echo ">> Compilation réussie"
    echo ">> Lancement du programme ..."
    java -cp "libs/opencsv-5.7.1.jar:libs/commons-lang3-3.12.0.jar:out" TransportNetwork
else
    echo ">> Erreur de compilation"
fi

