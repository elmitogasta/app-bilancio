# Bilancio

App Android per il bilancio famigliare: spese per categoria, budget con periodo di validità, neon verde/arancione/rosso sul budget giornaliero, inserimento manuale o a voce, archivio dei periodi esportabile in PDF ed Excel.

## Scaricare l'app

Dal telefono apri questo link e installa il file:

**https://github.com/elmitogasta/app-bilancio/releases/latest/download/Bilancio.apk**

Ogni modifica al codice ricompila l'app in automatico: per aggiornarla basta riscaricare l'APK dallo stesso link e installarlo sopra. I dati restano sul telefono.

## Come funziona il neon

- La quota di oggi è il residuo del budget a inizio giornata, al netto delle spese fisse di oggi, diviso i giorni rimasti (oggi compreso).
- Verde: le spese variabili di oggi sono sotto l'80% della quota.
- Arancione: tra l'80% e il 100%.
- Rosso: oltre la quota, o budget esaurito.
- Le categorie "spesa fissa" (Utenze, Abbonamenti, Assicurazioni e tasse) riducono budget e disponibile ma non accendono il neon.
