# PeopleRecog

App Android di prova: inquadra le persone e dice chi sono, quanti anni dimostrano, che espressione hanno e se fanno un gesto
(mano alzata, braccia alzate, saluto).

## Installare

Dal telefono, apri le [Release](https://github.com/smonkey51-maker/PeopleRecog/releases), scarica l'APK più recente e aprilo. Al primo avvio serve la rete, meglio il Wi-Fi: l'app scarica i modelli, una volta sola.

## Usare

1. **Aggiungi persona**, scrivi il nome e tieni inquadrata solo quella persona finché la barra è piena.
2. Da quel momento l'app la riconosce. Gli altri risultano "Sconosciuto".
3. In **Persone** si cancellano le registrazioni.

## Limiti

- Età ed espressione sono stime dal viso: l'età può sbagliare di parecchi anni.
- I gesti si leggono solo sulla persona più in vista.
- Registra solo chi è d'accordo. Riconoscere le emozioni sul lavoro o a scuola è vietato nell'UE.

## Quanto sono affidabili le stime

Misurato su foto con la risposta nota (non sul telefono):

- **Età:** l'errore medio è di 5-6 anni.
- **Espressione:** indovina 7-8 volte su 10, secondo la raccolta di foto; molto di più quando è sicura. Per questo
  l'app scrive "forse" o "espressione incerta" quando è indecisa.

## Privacy

L'app usa la rete solo per scaricare i modelli (da Hugging Face e GitHub, una volta) e i propri aggiornamenti dalle Release di GitHub; l'invio delle statistiche di ML Kit e di ONNX Runtime è disattivato. Le impronte dei visi restano nella memoria privata dell'app e non entrano nel backup. Ogni sei ore, col Wi-Fi, il controllo gira anche ad app chiusa: se l'app è ferma da mezz'ora e può installare app, la versione nuova si installa da sola.

## Modelli

Non stanno nell'APK: l'app li scarica al primo avvio (205 MB) e ne controlla l'impronta (`motore/Scorta.kt`). Quello dell'età è in `modelli/`, a un commit fisso: non va tolto.

| Uso | Modello | Licenza |
|---|---|---|
| Riconoscimento | SFace, OpenCV Zoo | Apache 2.0 |
| Espressione | media di FER MobileFaceNet (OpenCV Zoo), EmotiEffLib `enet_b0` e ViT `facial_emotions` | Apache 2.0 |
| Età | [MiVOLO v2](https://huggingface.co/iitolstykh/mivolo_v2), convertito in ONNX | **CC BY-NC 4.0: solo uso non commerciale** |

Visi e posa: Google ML Kit, sul dispositivo.
