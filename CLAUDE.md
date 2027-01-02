# PeopleRecog

- Si risponde in italiano.
- Ogni app deve potersi aggiornare da sola: all'apertura cerca la build nuova nelle Release e la propone con la finestra «C’è una versione nuova»; con «Aggiorna» resta solo la barra, la scarica e la installa. In più si aggiorna da sola in sottofondo: ogni ora un lavoro di Android (`AggiornaDaSola.kt`) cerca la build nuova, avvisa con una notifica Android («aggiornamento pronto», `AvvisoVersione.kt`) e la installa senza conferme, se l'app è ferma da mezz'ora; non nelle varianti per il Play Store (vale anche per le app future).

## Aspetto

PeopleRecog è una fotocamera: l'immagine prende tutto lo schermo e quasi niente le sta sopra. Un avviso in alto, in basso il tasto rotondo che registra una persona, ai lati persone e giro. Attorno ai visi un mirino: verde se si conosce, azzurro se è nuovo. Dove la fotocamera manca (permesso, primo avvio) il fondo ha mirini tenui.

Foto delle schermate senza fotocamera: `./gradlew testProvaUnitTest --tests '*FotoTest' -Pfoto=cartella`.

## Widget

Il mirino in home (`widget/WidgetMirino.kt`): apre la fotocamera e dice quante persone si conoscono, mai i nomi.
