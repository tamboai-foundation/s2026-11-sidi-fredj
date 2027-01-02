import hashlib
import uuid
import secrets
import json
import os


class GestionnaireCle:
    ################################ init des variables utilisables 
    def __init__(self):
        nonce_bytes = secrets.token_bytes(16) 
        nonce_int = int.from_bytes(nonce_bytes, byteorder='big')
        self.nonce=nonce_int
        self.encodage="utf-8"
        self.fichier_cle_maitre="cle_maitre.txt"
        self.fichier_conversation="conversation.json"

        if os.path.exists("cle_maitre.txt"):

            with open("cle_maitre.txt", "r", encoding="utf-8") as fichier:
                self.cle_maitre = fichier.read()

        else:

            self.cle_maitre = self.generer_cle_maitre()

            with open("cle_maitre.txt", "w", encoding="utf-8") as fichier:
                fichier.write(self.cle_maitre)
       
        self.id_conversation= self.generer_id_conversation()
        self.cle_session=self.generer_cle_session(self.cle_maitre,self.id_conversation)
        self.id_user=str(uuid.uuid4())
       
       
        ######################################

   
    def generer_id_conversation(self):
        return str(uuid.uuid4())
    
    def generer_cle_maitre(self):
        # Génère 32 octets aléatoires
        return secrets.token_hex(32)
  

    def generer_cle_session(self,cle_maitre, id_conversation):
        # Combinaison de la clé maître et de l'ID
        donnees = f"{cle_maitre}_{id_conversation}".encode()
        # Hachage pour obtenir une clé unique
        return hashlib.sha256(donnees).hexdigest()
    
    

nonce_bytes = secrets.token_bytes(16) 
nonce_int = int.from_bytes(nonce_bytes, byteorder='big')



class Conversation(GestionnaireCle):

    def rotation_gauche(self,valeur,bits):
        return((valeur <<bits)|(valeur>>(8-bits))) & 255

    def rotation_droite(self,valeur,bits):
        return((valeur>>bits) |(valeur<<(8-bits))) & 255

    def chiffrement_octer(self,message,multiplicateur=7,rotation=2):
        octet=message.encode(self.encodage)
        self.cle_session_int =  int(self.cle_session, 16)# il est en int
        self.message_chiffers=[]
        for valeur in octet:
            
            crypt1=(valeur + self.cle_session_int + self.nonce)%256
            crypt2=(crypt1 *multiplicateur)%256
            resultat=self.rotation_gauche(crypt2,rotation)
            
            self.message_chiffers.append(resultat)
        enregistere_fichier=self.enregister_conv(self.id_user,self.cle_session,self.nonce,self.message_chiffers)#enregistrement conv
        return self.message_chiffers
    def creer_ou_ecrire(self, nom_fichier, contenu):

        try:
            # Lire les conversations existantes
            with open(nom_fichier, "r", encoding=self.encodage) as fichier:
                donnees = json.load(fichier)

        except FileNotFoundError:
            donnees = []

        # Ajouter la nouvelle conversation
        donnees.append(contenu)

        # Enregistrer toutes les conversations
        with open(nom_fichier, "w", encoding=self.encodage) as fichier:
            json.dump(donnees, fichier, indent=4)

        

    def enregister_conv(self,id_user,cle_chiffrer,nonce,message_chiffers):
        conv={"id_user":id_user,
              "id_conversation":self.id_conversation,
              "cle_chiffrer":cle_chiffrer,
              "nonce":nonce,
              "message_chiffers":message_chiffers
              }
        

        self.creer_ou_ecrire(self.fichier_conversation,conv)
        #dechiffrement
        message_dechiffer=[]
        for message_chiffer in self.message_chiffers:
            resultat=self.dechiffrement_octer(message_chiffer,self.cle_session_int,self.nonce)
            message_dechiffer.append(resultat)
        message_de_fin=bytes(message_dechiffer).decode(self.encodage)
        print(f"massage envoyer {message_de_fin}")






    def dechiffrement_octer(self,valeur,cle,nonce,multiplicateur=7,rotation=2):
        ordre=self.rotation_droite(valeur,rotation)
         # 2. Trouver l'inverse du multiplicateur modulo 256
        inverse = pow(multiplicateur, -1, 256)
        decrypt1=(ordre *inverse) %256
        decrypt2=(decrypt1 - cle - nonce)%256
        return decrypt2


    
    

 

#conversation(1,121,"bonjour",102).chiffrement_octer("bonjour",121,102)




Conversation().chiffrement_octer("bonjour g !") #message 


Conversation().chiffrement_octer("bonjour gt!") #message 

