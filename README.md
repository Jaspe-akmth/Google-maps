
# Projet Algorithmique 2 – Recherche de plus court chemin multimodal

## Compilation et exécution
Nous avons mis en place deux méthodes pour exécuter le programme, car nous avons constaté des différences significatives dans les temps d'exécution en fonction de l'environnement. 
Le script Bash entraînait un  traitement  plus long chez une personne mais pas pour l'autre, 
tandis que l'exécution via IntelliJ permet d'obtenir des résultats finaux similaires.
Cette double option garantit donc une flexibilité et une optimisation du temps de calcul en fonction de l'environnement de développement utilisé.
### Méthode 1 : Via le script `run.sh`

Utilisez le script `run.sh` pour compiler et exécuter le projet Java (par défaut mettre `--no-penalty`) :

```bash
./run.sh --no-penalty
```

Ce script :
- Nettoie et recrée le dossier `out/`
- Compile les fichiers Java depuis `src/`
- Exécute la classe `Main`

> ⚠️ Assurez-vous que le script est exécutable :
```bash
chmod +x run.sh
```

---

### Méthode 2 : Via IntelliJ IDEA

1. Ouvrez IntelliJ IDEA.
2. Allez dans **Run → Edit Configurations...**.
3. Dans le champ **Program Arguments**, ajoutez les paramètres souhaités (par exemple : `--no-penalty` ou `--avoid=TRAM --walk=4.0`).
4. Sélectionnez la configuration correspondante et cliquez sur **Run**.

---

## Options disponibles

Vous pouvez personnaliser le comportement du calcul de trajet via des arguments passés à `run.sh` ou dans les paramètres d'exécution de IntelliJ :

| Option              | Description                                               | Exemple                             |
|---------------------|-----------------------------------------------------------|-------------------------------------|
| `--walk=COEFF`      | Pondère le coût de la marche à pied                       | `--walk=3.0`                        |
| `--transfer=SEC`    | Pénalité en secondes pour chaque changement de ligne      | `--transfer=600`                    |
| `--avoid=TYPES`     | Ignore certains modes de transport (liste séparée par virgules) | `--avoid=TRAM,BUS,METRO,WALK`       |
| `--costs=TYPE:C`    | Coût personnalisé par type de transport                   | `--costs=BUS:2.0,TRAM:3.0,WALK:1.5` |
| `--no-penalty`      | Désactive toutes les pondérations (tout à 1)              | `--no-penalty`                      |

---

## Exemples d'exécution

**Exécution sans contrainte (comportement neutre, comme à l'origine) :**
```bash
./run.sh --no-penalty
```
ou dans IntelliJ :
```
--no-penalty
```

---

**Éviter les trams et pénaliser la marche :**
```bash
./run.sh --avoid=TRAM --walk=4.0
```
ou dans IntelliJ :
```
--avoid=TRAM --walk=4.0
```

---

**Personnaliser les coûts de transport :**
```bash
./run.sh --costs=BUS:2.0,TRAM:3.0,WALK:5.0
```
ou dans IntelliJ :
```
--costs=BUS:2.0,TRAM:3.0,WALK:5.0
```

---

**Aucune option : comportement par défaut pondéré**
```bash
./run.sh
```
ou dans IntelliJ :
```
--no-penalty
```

---

## Structure du projet

- `src/` : fichiers sources Java
- `run.sh` : script de compilation et exécution
- `README.md` : ce fichier de documentation