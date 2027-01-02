def cacher(message , cle):
    resultat = []
    avant = 0 
    for octet in message:
        nouveau = (octet + cle + avant) % 256
        resultat.append(nouveau)
        avant = nouveau
    return bytes(resultat)

def retrouver(secret,cle):
    resultat = []
    avant = 0
    for octet in secret:
        original = (octet - cle - avant) % 256
        resultat.append(original)
        avant = octet
    return bytes(resultat)
