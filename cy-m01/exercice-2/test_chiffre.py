import unittest

from chiffre import chiffrer, dechiffrer


class TestChiffre(unittest.TestCase):
    def test_exemple_calcule_a_la_main(self):
        # clé "bc" = [1, 2], pas 3 : décalages 1, 5, 7, 11
        self.assertEqual(chiffrer("aaaa", "bc", 3), "bfhl")

    def test_aller_retour(self):
        message = "Bonjour l'équipe, rendez-vous à 18h !"
        secret = chiffrer(message, "Fredj", 7)
        self.assertNotEqual(secret, message)
        self.assertEqual(dechiffrer(secret, "Fredj", 7), message)

    def test_majuscules_et_ponctuation_conservees(self):
        self.assertEqual(chiffrer("Ab, c!", "b", 0), "Bc, d!")

    def test_boucle_apres_z(self):
        self.assertEqual(chiffrer("z", "b", 0), "a")

    def test_chaque_parametre_change_le_resultat(self):
        reference = chiffrer("messagerie", "sidi", 1)
        self.assertNotEqual(chiffrer("messagerie", "sidj", 1), reference)
        self.assertNotEqual(chiffrer("messagerie", "sidi", 2), reference)

    def test_cas_particulier_cesar(self):
        # mot-clé d'une lettre et pas nul = simple décalage
        self.assertEqual(chiffrer("abc", "d", 0), "def")

    def test_cles_equivalentes(self):
        # Limite connue : mot-clé de longueur paire, pas + 13 et une lettre
        # sur deux décalée de 13 donnent exactement le même chiffrement.
        message = "a" * 100
        self.assertEqual(chiffrer(message, "abcd", 1), chiffrer(message, "aocq", 14))

    def test_mot_cle_invalide(self):
        for mauvais in ("", "ab1", "clé"):
            with self.assertRaises(ValueError):
                chiffrer("test", mauvais, 1)


if __name__ == "__main__":
    unittest.main()
