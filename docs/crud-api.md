# API CRUD

Tutte le API richiedono una sessione autenticata. Sono API di gestione, con accesso
all'intera risorsa per chi possiede il relativo permesso, non API self-service del cliente.
I permessi si applicano sui servizi tramite Spring Method Security.

## Operazioni comuni

| Metodo | Percorso | Risultato |
| --- | --- | --- |
| GET | /api/v1/{risorsa}?page=0&size=20 | 200, elenco paginato |
| GET | /api/v1/{risorsa}/{id} | 200, dettaglio |
| POST | /api/v1/{risorsa} | 201, DTO creato e header Location |
| PUT | /api/v1/{risorsa}/{id} | 200, DTO aggiornato |
| DELETE | /api/v1/{risorsa}/{id} | 204, nessun corpo |

Gli ID sono UUID generati dal server. La pagina parte da zero; size va da 1 a 100.
L'ordinamento è stabile per ID. La risposta dell'elenco contiene content, page, size,
totalElements e totalPages. PUT sostituisce i valori dei campi: i campi obbligatori
devono essere inviati; quelli facoltativi omessi diventano null. PATCH non è esposto.

POST, PUT e DELETE richiedono l'header CSRF ottenuto da /api/v1/auth/csrf.
Le relazioni sono indicate con UUID nei campi *Id, non con oggetti annidati.
Le risposte non espongono entity JPA o collezioni ricorsive.

Gli articoli accettano `note`, testo facoltativo anche su più righe, in POST e PUT.
Il campo è restituito in dettaglio, elenco e ricerca; null (o omesso nel PUT)
elimina le note. La migrazione V12 aggiunge la colonna PostgreSQL `text`,
lasciando null per gli articoli esistenti.

Anche i clienti accettano `note`, testo facoltativo multilinea, in POST e PUT,
restituito in dettaglio, elenco e ricerca. Null o campo omesso nel PUT elimina
le note. La migrazione V13 aggiunge la colonna `text` senza modificare gli altri
dati dei clienti esistenti, le cui note restano null.

I clienti espongono inoltre `telefono`, stringa facoltativa fino a 50 caratteri,
in POST, PUT e risposte di dettaglio, elenco e ricerca. Sono conservati prefissi,
zeri iniziali e separatori; non viene imposta una formattazione nazionale.
Null o campo omesso nel PUT cancella il valore. La migrazione V14 aggiunge
`telefono varchar(50)`, inizialmente null per i clienti esistenti.

## Risorse e permessi

I codici nella tabella sono salvati in permission.name. Spring li espone come authorities
con prefisso PERM_. READ abilita GET; WRITE abilita POST, PUT e DELETE.
WRITE non implica automaticamente READ.

| Risorsa | Entity | Permesso lettura | Permesso scrittura |
| --- | --- | --- | --- |
| /api/v1/users | User | USER_READ | USER_WRITE |
| /api/v1/roles | Role | ROLE_READ | ROLE_WRITE |
| /api/v1/permissions | Permission | PERMISSION_READ | PERMISSION_WRITE |
| /api/v1/user-roles | UserRole | USER_ROLE_READ | USER_ROLE_WRITE |
| /api/v1/role-permissions | RolePermission | ROLE_PERMISSION_READ | ROLE_PERMISSION_WRITE |
| /api/v1/categorie | Categoria | CATEGORIA_READ | CATEGORIA_WRITE |
| /api/v1/articoli | Articolo | ARTICOLO_READ | ARTICOLO_WRITE |
| /api/v1/file-assets | FileAsset | FILE_ASSET_READ | FILE_ASSET_WRITE |
| /api/v1/immagini-articolo | ImmagineArticolo | IMMAGINE_ARTICOLO_READ | IMMAGINE_ARTICOLO_WRITE |
| /api/v1/documenti-articolo | DocumentoArticolo | DOCUMENTO_ARTICOLO_READ | DOCUMENTO_ARTICOLO_WRITE |
| /api/v1/tipi-intervento | TipoIntervento | TIPO_INTERVENTO_READ | TIPO_INTERVENTO_WRITE |
| /api/v1/tipi-impianto | TipoImpianto | TIPO_IMPIANTO_READ | TIPO_IMPIANTO_WRITE |
| /api/v1/tipi-assistenza | TipoAssistenza | TIPO_ASSISTENZA_READ | TIPO_ASSISTENZA_WRITE |
| /api/v1/fornitori | Fornitore | FORNITORE_READ | FORNITORE_WRITE |
| /api/v1/clienti | Cliente | CLIENTE_READ | CLIENTE_WRITE |
| /api/v1/impianti | Impianto | IMPIANTO_READ | IMPIANTO_WRITE |
| /api/v1/clienti-impianti | ClienteImpianto | CLIENTE_IMPIANTO_READ | CLIENTE_IMPIANTO_WRITE |
| /api/v1/impianti-articoli | ImpiantoArticolo | IMPIANTO_ARTICOLO_READ | IMPIANTO_ARTICOLO_WRITE |
| /api/v1/assistenze | Assistenza | ASSISTENZA_READ | ASSISTENZA_WRITE |
| /api/v1/interventi | Intervento | INTERVENTO_READ | INTERVENTO_WRITE |
| /api/v1/user-interventi | UserIntervento | USER_INTERVENTO_READ | USER_INTERVENTO_WRITE |
| /api/v1/bolle | Bolla | BOLLA_READ | BOLLA_WRITE |
| /api/v1/bolle-articoli | BollaArticolo | BOLLA_ARTICOLO_READ | BOLLA_ARTICOLO_WRITE |

V4 inserisce i 46 codici, senza assegnazioni automatiche o account predefiniti.
Per abilitare un operatore, collegare i permessi al suo ruolo tramite role_permission
e il ruolo all'utente tramite user_role. L'accesso iniziale deve essere predisposto
da un amministratore nel database; non esiste un endpoint pubblico di bootstrap.
Una volta configurati i permessi di gestione, le associazioni sono gestibili tramite API.

Le modifiche delle assegnazioni `/api/v1/user-roles` (POST, PUT, DELETE)
richiedono sia il ruolo `ADMIN` sia il permesso `USER_ROLE_WRITE`.
Il solo permesso di scrittura o il solo ruolo amministrativo non sono sufficienti.

I permessi USER_WRITE, ROLE_WRITE, PERMISSION_WRITE, USER_ROLE_WRITE e
ROLE_PERMISSION_WRITE sono privilegi amministrativi: consentono di modificare account
o autorizzazioni e devono essere assegnati soltanto ad amministratori fidati.
I permessi della sessione restano quelli del login: modifiche alle assegnazioni richiedono
un nuovo accesso. Stato e versione credenziali sono verificati a ogni richiesta: reset
password e modifiche amministrative a password, email o stato revocano le sessioni.

## Esempi

POST /api/v1/categorie:

```json
{"nome":"Sensori","descrizione":"Sensori di apertura"}
```

POST /api/v1/articoli:

```json
{
  "categoriaId":"00000000-0000-4000-8000-000000000001",
  "codiceArticolo":"SENS-01",
  "descrizione":"Sensore di apertura",
  "marca":"Marca",
  "modello":"Modello",
  "costo":19.95,
  "disponibili":0
}
```

POST /api/v1/clienti-impianti:

```json
{
  "clienteId":"00000000-0000-4000-8000-000000000002",
  "impiantoId":"00000000-0000-4000-8000-000000000003"
}
```

Gli UUID degli esempi sono illustrativi e vanno sostituiti con record esistenti.
I campi completi sono definiti nei record Request e Response di ciascun package dto.

## Utenti e password

User Request contiene email, password, status, emailVerifiedAt, nome e cognome.
POST richiede password; PUT con password null o omessa conserva l'hash esistente.
Una password fornita deve contenere almeno 12 caratteri e al massimo 72 byte UTF-8
(limite BCrypt). Il server genera l'hash tramite PasswordEncoder; non accetta hash
come credenziale da salvare direttamente. Le risposte non contengono password o hash.
status accetta ACTIVE, DISABLED e LOCKED. Queste API sono amministrative, non registrazione pubblica.

## Validazioni ed errori

- 400 INVALID_REQUEST: campi mancanti/non validi, JSON errato o UUID non valido.
- 400 INVALID_PAGINATION: page negativa o size fuori intervallo.
- 400 INVALID_REFERENCE: un ID associato non esiste.
- 400 INVALID_PASSWORD: password mancante in creazione o fuori dai limiti.
- 400 INVALID_DATE_RANGE: assistenza con dataFine non successiva a dataInizio.
- 400 INCONSISTENT_ASSISTANCE: intervento associato a una copertura di un altro impianto.
- 401 UNAUTHENTICATED: sessione non autenticata.
- 403 FORBIDDEN: permesso insufficiente.
- 403 INVALID_CSRF_TOKEN: token CSRF mancante o non valido.
- 404 NOT_FOUND: risorsa richiesta inesistente.
- 409 DATA_CONFLICT: violazione di un vincolo database, ad esempio duplicato o cancellazione
  di un record ancora referenziato.

Le cancellazioni non si propagano alle relazioni: occorre gestire esplicitamente i record
dipendenti. Gli errori non riportano SQL, hash o contenuti delle credenziali.
I controlli di coerenza dell'assistenza sono applicati quando si crea o aggiorna un intervento;
spostamenti successivi delle assistenze fra impianti e regole sullo storico richiedono un flusso applicativo dedicato.
Le API file-assets gestiscono soltanto metadati; non effettuano upload o cancellazioni di file fisici.
Non sono introdotte regole automatiche di giacenza, pagamenti o fatturazione.

## Assistenze a livello di impianto

POST/PUT `/api/v1/assistenze` e le relative risposte usano `impiantoId` (UUID
obbligatorio) al posto di `articoloId`. Restano `tipoAssistenzaId`, `dataInizio`,
`dataFine` e `note`. Un impianto può avere più assistenze, anche senza articoli.
La fine deve essere successiva all'inizio. Gli interventi possono riferire una
assistenza solo se il suo `impiantoId` coincide con quello dell'intervento.
I client che usavano `articoloId` devono aggiornare payload, etichette e filtri.

## Verifica

CrudApiTests esercita POST, GET elenco/dettaglio, PUT e DELETE per tutte le 23 risorse,
includendo associazioni reali in PostgreSQL. Controlla inoltre permessi, CSRF,
password, validazione, paginazione, riferimenti inesistenti e conflitti.


## Catalogo e articoli installati

`/api/v1/articoli` gestisce il catalogo (categoria, codice, descrizione, marca,
modello, costo e disponibili). `disponibili` è obbligatorio, intero >= 0 e viene
modificato manualmente. `/api/v1/impianti-articoli` gestisce le associazioni con
`articoloId`, `impiantoId`, `quantita` e `stato`: impianto e articolo obbligatori,
quantità intera >= 1 e una sola riga per coppia. I duplicati restituiscono 409.
Le immagini, i documenti e `/api/v1/bolle-articoli` usano `articoloId`.
I numeri frazionari nei campi interi vengono rifiutati, senza troncamento.
Installazioni e bolle non aggiornano automaticamente `disponibili` in questa versione.

## Date degli interventi

La migrazione V15 rinomina `intervento.data` in `data_programmazione` conservando
integralmente i valori esistenti. Aggiunge `data_inizio` e `data_fine`, inizialmente
null. Le tre colonne sono `timestamptz`; le API usano istanti ISO 8601 con offset
(o `Z`) e i moduli mostrano data e ora nel fuso locale del browser.

Il DTO usa `data_programmazione`, `dataInizio` e `dataFine`; il vecchio campo
`data` non fa più parte del contratto. Aggiornare frontend e backend insieme.

- POST `/api/v1/interventi`: richiede ruolo `ADMIN`, permesso `INTERVENTO_WRITE`
  e `data_programmazione` valorizzata.
- PUT: richiede `INTERVENTO_WRITE`. Solo ADMIN può cambiare la programmazione.
  Un non amministratore può omettere il campo o reinviare lo stesso istante;
  un valore diverso restituisce 403. Null/omesso conserva la programmazione.
- `dataInizio` e `dataFine` sono facoltativi; nel PUT null/omesso li cancella.
  Una fine valorizzata richiede l'inizio e non può precederlo
  (`400 INVALID_INTERVENTION_TIMES`, con vincolo equivalente nel database).
- GET dettaglio ed elenco restituiscono i tre campi con `INTERVENTO_READ`.

La creazione imposta la programmazione senza inventare orari effettivi. Alla
modifica, l'interfaccia precompila l'inizio mancante con la programmazione e la
sola data di fine mancante con il giorno programmato. L'ora di fine rimane vuota:
finché non è inserita, `dataFine` è null. Gli orari già salvati hanno precedenza
sulla precompilazione. Elenco, filtro e storico impianto usano la programmazione.

## Telefono utente

La migrazione V16 aggiunge `app_user.telefono varchar(50)`, facoltativo e null
per gli utenti esistenti. `POST /api/v1/users`, `POST /api/v1/users/provision`
e `PUT /api/v1/users/{id}` accettano `telefono`, stringa fino a 50 caratteri.
Dettaglio, elenco e ricerca utenti lo restituiscono. Null o campo omesso nel PUT
cancella il valore, coerentemente con gli altri campi facoltativi.
Prefissi, zeri iniziali e separatori sono conservati. I permessi esistenti
rimangono applicati; cambiare solo il telefono non invalida le credenziali,
non modifica password, stato, ruoli o verifica email.

## Note interne degli interventi

La migrazione V17 aggiunge `intervento.note_interne text`, facoltativo.
`noteInterne` è riservato al ruolo `ADMIN`, oltre ai normali permessi
`INTERVENTO_READ` per leggere e `INTERVENTO_WRITE` per scrivere.
Solo ADMIN può inserirlo in creazione e modificarlo nel PUT; per ADMIN,
null o campo omesso nel PUT cancella le note interne.

Per gli altri utenti il campo è escluso dalle risposte di dettaglio, elenco e
aggiornamento. Un PUT con un valore non null (anche stringa vuota) restituisce
403 prima di modificare l'entità. Campo omesso o null conserva sempre le note
interne, permettendo ai tecnici di aggiornare gli altri dati senza cancellarle.
La POST resta riservata ad ADMIN. Il frontend mostra textarea e dettaglio delle
note interne solo agli ADMIN; le note ordinarie mantengono i permessi esistenti.

## Interventi giornalieri e storico impianto (TASK 7)

Per gli utenti non ADMIN, elenco e dettaglio degli interventi richiedono
l'assegnazione all'utente autenticato e la programmazione nel giorno corrente
in Europe/Rome. Il filtro viene applicato prima della paginazione. La finestra
va dalle 00:00 incluse alle 00:00 del giorno successivo escluse, anche nei giorni
di cambio dell'ora legale. Il PUT applica gli stessi vincoli e impedisce di
cambiare impianto o programmazione. I controlli usano l'orologio del server.
POST e DELETE degli interventi richiedono ADMIN e INTERVENTO_WRITE.

GET /api/v1/interventi/{id}/storico?page=0&size=20 richiede INTERVENTO_READ e
l'accesso all'intervento indicato. Restituisce una pagina degli interventi
dello stesso impianto programmati prima dell'inizio del giorno corrente,
ordinati dal più recente (id come spareggio). Include interventi assegnati ad
altri tecnici, esclusivamente per consultazione. Non concede accesso al GET
ordinario o al PUT degli interventi storici; non espone noteInterne ai non ADMIN.

Anche elenco e dettaglio di user-interventi sono limitati agli interventi
assegnati del giorno per i non ADMIN; comprendono tutti i partecipanti di tali
interventi. POST, PUT e DELETE delle assegnazioni richiedono ADMIN oltre a
USER_INTERVENTO_WRITE. I permessi READ restano necessari per la consultazione.
Gli interventi esistenti senza assegnazioni restano visibili agli Admin: per
renderli operativi ai tecnici occorre assegnarli e programmarli.
