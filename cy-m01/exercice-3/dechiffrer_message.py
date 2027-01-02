import hashlib
import uuid
import secrets
import json
import os


def generer_cle_session(cle_maitre, id_conversation):
    # Combinaison de la clé maître et de l'ID
    donnees = f"{cle_maitre}_{id_conversation}".encode()
    # Hachage pour obtenir une clé unique
    return hashlib.sha256(donnees).hexdigest()

def rotation_droite(valeur,bits):
    return((valeur>>bits) |(valeur<<(8-bits))) & 255

def dechiffrement_octer(valeur,cle,nonce,multiplicateur=7,rotation=2):
    ordre=rotation_droite(valeur,rotation)
        # 2. Trouver l'inverse du multiplicateur modulo 256
    inverse = pow(multiplicateur, -1, 256)
    decrypt1=(ordre *inverse) %256
    decrypt2=(decrypt1 - cle - nonce)%256
    return decrypt2

def recuperation(fichier_cle_maitre,fichier_conversation,user1_id_conversation):
    if os.path.exists(fichier_cle_maitre):
        with open(fichier_cle_maitre, "r", encoding="utf-8") as fichier:
            cle_maitre =fichier.read()
        
    else:
        cle_maitre=None

        

   

    with open(fichier_conversation, "r", encoding="utf-8") as fichier:
        data = json.load(fichier)


    for conv in data:
        if conv["id_conversation"]==user1_id_conversation:

            message_chiffers=conv["message_chiffers"]
            cle_chiffrer=conv["cle_chiffrer"]
            cle_session_int=  int(cle_chiffrer, 16)# il est en int
            nonce=conv["nonce"]
    
            touver=True
            break
        else:
            touver=False

    if touver==False:
        print("message non trouver")

    if touver==True:
        message_dechiffer=[]

        for message_chiffer in message_chiffers:
            resultat=dechiffrement_octer(message_chiffer,cle_session_int,nonce)
            message_dechiffer.append(resultat)
        message_de_fin=bytes(message_dechiffer).decode("utf-8")
        print(f"massage dechiffer {message_de_fin}")




fichier_cle_maitre="cle_maitre.txt"
fichier_conversation="conversation.json"
user1_id_conversation="5820877f-beae-42be-9d86-bb4a183f6175"
recuperation(fichier_cle_maitre,fichier_conversation,user1_id_conversation)



user2_id_conversation= "622c2d57-e60c-4326-9760-0bca0018cf3b" # pour dechiffrer le message il faut id de la conversation qui est dans le json
recuperation(fichier_cle_maitre,fichier_conversation,user2_id_conversation)