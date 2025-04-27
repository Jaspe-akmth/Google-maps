#!/bin/bash
#!/bin/bash

echo -e "\033[1;34m>> Nettoyage de out/ ...\033[0m"
rm -rf out
mkdir out

echo -e "\033[1;34m>> Compilation ...\033[0m"
javac -cp "src" -d out src/TransportNetwork.java

if [ $? -eq 0 ]; then
    echo -e "\033[1;32m>> Compilation réussie\033[0m"
    echo -e "\033[1;34m>> Lancement du programme ...\033[0m"
    java -Xmx8G -cp "out" TransportNetwork
else
    echo -e "\033[1;31m>> Erreur de compilation\033[0m"
    exit 1
fi






