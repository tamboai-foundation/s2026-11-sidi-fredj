"""Décalage progressif à mot-clé.

Méthode fixe : chaque lettre est décalée dans l'alphabet.
Paramètres   : un mot-clé et un pas.
    décalage de la lettre n° i = (rang de mot_cle[i % longueur] + pas * i) % 26

Les majuscules sont conservées. Tout ce qui n'est pas a-z / A-Z
(espaces, chiffres, ponctuation, lettres accentuées) reste tel quel
et ne fait pas avancer i.
"""
import string

ALPHABET = string.ascii_lowercase


def _rangs(mot_cle):
    if not mot_cle or any(c not in ALPHABET for c in mot_cle.lower()):
        raise ValueError("Le mot-clé doit contenir uniquement des lettres a-z.")
    return [ALPHABET.index(c) for c in mot_cle.lower()]


def _transformer(texte, mot_cle, pas, sens):
    cle = _rangs(mot_cle)
    resultat = []
    i = 0  # compte les lettres chiffrées, pas les caractères
    for c in texte:
        if c not in string.ascii_letters:
            resultat.append(c)
            continue
        decalage = cle[i % len(cle)] + pas * i
        lettre = ALPHABET[(ALPHABET.index(c.lower()) + sens * decalage) % 26]
        resultat.append(lettre.upper() if c.isupper() else lettre)
        i += 1
    return "".join(resultat)


def chiffrer(texte, mot_cle, pas):
    return _transformer(texte, mot_cle, pas, 1)


def dechiffrer(texte, mot_cle, pas):
    return _transformer(texte, mot_cle, pas, -1)
