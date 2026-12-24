# PeopleRecog

App Android di prova: inquadra le persone e dice chi sono, quanti anni dimostrano, che espressione hanno e se fanno un gesto
(mano alzata, braccia alzate, saluto).

## Compilare

Serve `python3` con `onnx` e `onnxruntime` (riducono il modello dell'età).

## Installare

Dal telefono, apri le [Release](https://github.com/smonkey51-maker/PeopleRecog/releases), scarica l'APK più recente e aprilo.

## Usare

1. **Aggiungi persona**, scrivi il nome e tieni inquadrata solo quella persona finché la barra è piena.
2. Da quel momento l'app la riconosce. Gli altri risultano "Sconosciuto".
3. In **Persone** si cancellano le registrazioni.

## Limiti

- Età ed espressione sono stime dal viso: l'età può sbagliare di parecchi anni.
- I gesti si leggono solo sulla persona più in vista.
- Registra solo chi è d'accordo. Riconoscere le emozioni sul lavoro o a scuola è vietato nell'UE.

## Privacy

L'app non ha il permesso di usare la rete. Le impronte dei visi restano nella memoria privata dell'app e non entrano nel backup.

## Modelli (scaricati durante la compilazione)

| Uso | Modello | Licenza |
|---|---|---|
| Riconoscimento | SFace, OpenCV Zoo | Apache 2.0 |
| Espressione | FER MobileFaceNet, OpenCV Zoo | Apache 2.0 |
| Età | ViT `age-gender-prediction`, pesi ridotti a 8 bit | Apache 2.0 |

Visi e posa: Google ML Kit, sul dispositivo.
