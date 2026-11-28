# Calcolatrice (magica)

Calcolatrice Android dall'aspetto normale con un **Toxic force** nascosto su data e ora.

## Installazione
1. Vai su **Releases** (colonna a destra del repository) e scarica `Calcolatrice.apk` dall'ultima build.
2. Aprilo sul telefono; se Android lo chiede, consenti "Installa app sconosciute" per il browser o il gestore file.
3. L'icona si chiama semplicemente **Calcolatrice**.

## Come si usa
- Normalmente è una calcolatrice vera (precedenza di × e ÷, percentuale, virgola).
- **Force:** quando vuoi che uno spettatore aggiunga "un numero a caso", **tieni premuto il tasto +** invece di toccarlo.
  Da lì, qualsiasi tasto numerico venga premuto, escono le cifre che portano il totale al numero obiettivo.
  Se preme `=` prima di aver finito, le cifre mancanti si completano da sole.
  Il backspace subito dopo l'aggancio annulla il force.
- **Impostazioni segrete:** tieni premuto sul display. Puoi scegliere:
  - formato data/ora (GGMMAAAAHHMM, GGMMAAHHMM, HHMMGGMMAAAA, GGMMHHMM);
  - minuti di anticipo: l'obiettivo è l'ora dell'aggancio + N minuti (predefinito 1);
  - un numero personalizzato fisso al posto di data/ora;
  - separatore delle migliaia.

## Note
- Il numero da far digitare ha tante cifre quante l'obiettivo (12 col formato completo): chiedi allo spettatore "una dozzina di tasti a caso".
- Se il giorno (o l'ora, nel formato HHMM…) inizia con 0, lo zero iniziale non compare nel risultato: per esempio 05/12 diventa 512…
- L'obiettivo deve essere più grande del totale parziale, altrimenti il force non si aggancia.
