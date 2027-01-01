# PeopleRecog

- Si risponde in italiano.
- Ogni app deve potersi aggiornare da sola: all'apertura cerca la build nuova nelle Release e la propone con la finestra «C’è una versione nuova»; con «Aggiorna» resta solo la barra, la scarica e la installa. In più si aggiorna da sola in sottofondo: ogni sei ore un lavoro di Android (`AggiornaDaSola.kt`) cerca la build nuova e la installa senza conferme, se l'app è ferma da mezz'ora; non nelle varianti per il Play Store (vale anche per le app future).
