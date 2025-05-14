
# Projet Algorithmique 2 – Recherche de plus court chemin multimodal

## Compilation et exécution

Utilisez le script `run.sh` pour compiler et exécuter le projet Java (par défaut mettre --no-penalty):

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

## Options disponibles

Vous pouvez personnaliser le comportement du calcul de trajet via des arguments passés à `run.sh` :

| Option              | Description                                               | Exemple                                  |
|---------------------|-----------------------------------------------------------|-------------------------------------------|
| `--walk=COEFF`      | Pondère le coût de la marche à pied                       | `--walk=3.0`                              |
| `--transfer=SEC`    | Pénalité en secondes pour chaque changement de ligne      | `--transfer=600`                          |
| `--avoid=TYPES`     | Ignore certains modes de transport (liste séparée par virgules) | `--avoid=TRAM,BUS`                    |
| `--costs=TYPE:C`    | Coût personnalisé par type de transport                   | `--costs=BUS:2.0,TRAM:3.0,WALK:1.5`       |
| `--no-penalty`      | Désactive toutes les pondérations (tout à 1)              | `--no-penalty`                            |

---

## Exemples d'exécution

**Exécution sans contrainte (comportement neutre, comme à l'origine) :**
```bash
./run.sh --no-penalty
```

**Éviter les trams et pénaliser la marche :**
```bash
./run.sh --avoid=TRAM --walk=4.0
```

**Personnaliser les coûts de transport :**
```bash
./run.sh --costs=BUS:2.0,TRAM:3.0,WALK:5.0
```

**Aucune option : comportement par défaut pondéré**
```bash
./run.sh
```

---

## Structure du projet

- `src/` : fichiers sources Java
- `run.sh` : script de compilation et exécution
- `README.md` : ce fichier de documentation
