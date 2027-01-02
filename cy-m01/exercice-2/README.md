# CY-M01, exercice 2 : décalage progressif à mot-clé

**Méthode (fixe)** : décaler chaque lettre dans l'alphabet.
**Paramètres** : un mot-clé et un pas (0 à 25).

`décalage(i) = (rang(mot_cle[i mod L]) + pas × i) mod 26`

## Utilisation
```python
from chiffre import chiffrer, dechiffrer
secret = chiffrer("Bonjour", "sidi", 3)
dechiffrer(secret, "sidi", 3)  # "Bonjour"
```

## Tests
`python -m unittest -v`

## Nombre de clés (mot-clé de 6 lettres)
26^6 × 26 = 8 031 810 176 réglages, mais 4 015 905 088 chiffrements différents :
pour une longueur paire, certains réglages sont équivalents (voir `test_cles_equivalentes`).

## Limites
- Beaucoup de clés ne veut pas dire sûr : quelques lettres claires connues révèlent les décalages.
- La suite des décalages se répète, ce qu'une analyse statistique peut exploiter.
- Lettres accentuées, chiffres et ponctuation restent visibles.
- Exercice pédagogique : à ne pas utiliser pour protéger de vraies données.
