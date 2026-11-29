# Articoli installati

`POST /api/v1/impianti` e `PUT /api/v1/impianti/{id}` accettano il campo facoltativo `articoli`:

```json
{
  "articoli": [
    { "articoloId": "UUID dell'articolo", "quantita": 3 }
  ]
}
```

Il campo si aggiunge ai dati obbligatori dell'impianto. Impianto e associazioni sono salvati in una sola transazione: un riferimento inesistente o un errore annulla tutte le modifiche. In modifica la lista sostituisce gli articoli associati; `[]` li rimuove tutti, mentre campo omesso o `null` conserva le associazioni. Sono accettati al massimo 500 articoli distinti, con quantità intere tra 1 e 2147483647. I duplicati sono rifiutati con 400. Le nuove associazioni hanno stato `INSTALLATO`; le associazioni conservate mantengono ID e stato. Non viene modificata la disponibilità di magazzino.

Tutte le scritture sugli impianti richiedono ruolo `ADMIN` e `IMPIANTO_WRITE`. Inviare `articoli`, anche vuoto, richiede anche `ARTICOLO_READ` e `IMPIANTO_ARTICOLO_WRITE`. Le scritture sulle API CRUD `impianti-articoli` richiedono anch'esse `ADMIN` e il permesso di scrittura dedicato. Anche le scritture delle associazioni cliente-impianto e il ricalcolo coordinate richiedono `ADMIN`, oltre ai permessi esistenti. CSRF e sessione autenticata rimangono obbligatori; il ruolo non sostituisce i permessi.

`GET /api/v1/impianti/{id}/articoli` restituisce una lista con `articoloId`, `codiceArticolo`, `descrizione`, `quantita`. Richiede `IMPIANTO_READ`, `ARTICOLO_READ`, `IMPIANTO_ARTICOLO_READ`; impianto inesistente: 404.

`GET /api/v1/articoli/search?codiceArticolo=CAM&categoriaId=UUID&page=0&size=20` ricerca per sottostringa del codice senza distinzione tra maiuscole e minuscole e filtra per categoria. I filtri sono facoltativi e combinati in AND; `%` e `_` sono caratteri letterali. Richiede `ARTICOLO_READ`. Restituisce il consueto contenitore paginato (`content`, `page`, `size`, `totalElements`, `totalPages`), ordinato per codice e ID. Codice: massimo 64 caratteri; pagina non negativa; dimensione da 1 a 100.

Il frontend carica le categorie con `CATEGORIA_READ`. In modifica abilita il selettore solo con i permessi di lettura e scrittura degli articoli associati. Ricerca e selezione non inviano scritture: il pulsante «Salva» invia un unico POST/PUT. «Annulla» scarta la selezione locale. Un errore nel caricamento delle associazioni blocca il salvataggio fino al recupero, evitando di inviare una lista vuota involontariamente.

Non sono necessarie migrazioni: viene riutilizzata `impianto_articolo` con il vincolo univoco impianto/articolo e la quantità positiva già presenti nello schema.

## Clienti nello stesso modulo

Anche i clienti associati si modificano da «Modifica impianto», con lo stesso pulsante «Salva». Il PUT accetta `clientiIds`: lista vuota per rimuovere tutti i collegamenti, campo omesso o null per conservarli. La modifica richiede `CLIENTE_READ`, `CLIENTE_IMPIANTO_READ` e `CLIENTE_IMPIANTO_WRITE`, oltre al ruolo ADMIN e a IMPIANTO_WRITE. Dati, articoli e clienti partecipano alla stessa transazione.
