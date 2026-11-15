# Creazione utenti da amministratore — report di intervento

Data: 15 novembre 2026.

## Risultato funzionale

Nella pagina Utenti del frontend (`/#area/utenti`) è disponibile il pulsante **Crea** per gli amministratori con `USER_WRITE`. Il form raccoglie nome, cognome ed e-mail, e permette di selezionare più ruoli, incluso Admin. Non richiede una password all'amministratore.

Dopo il salvataggio vengono mostrati la password temporanea, il pulsante per copiarla e l'esito dell'invio e-mail. L'account è immediatamente `ACTIVE`, senza passaggio obbligatorio di verifica e-mail. Il nuovo utente deve sostituire la password al primo accesso; dopo il cambio deve effettuare nuovamente il login.

## Implementazione backend

### Schema e compatibilità

La migrazione Flyway `V11__require_initial_password_change.sql` aggiunge alla tabella `app_user` il booleano `password_change_required`, non nullo e con default `false`. Gli account già esistenti non sono obbligati a cambiare password. La migrazione V10 già presente nel workspace non è stata modificata.

Il campo è mappato in `User` e viene incluso nel profilo di autenticazione come `passwordChangeRequired`, sia al login sia in `/auth/me`. Il profilo restituisce i codici dei ruoli e dei permessi in maiuscolo, coerentemente con le authorities Spring Security: il ruolo predefinito `Admin` diventa quindi `ADMIN` anche per il frontend.

### API aggiunte

| Metodo e percorso | Input | Risultato e autorizzazione |
| --- | --- | --- |
| `POST /api/v1/users/provision` | `nome`, `cognome`, `email`, `roleIds` (array, anche vuoto) | `201` con `id`, `temporaryPassword`, `emailSent`; richiede `ADMIN` e `USER_WRITE`; con ruoli non vuoti anche `USER_ROLE_WRITE` |
| `POST /api/v1/users/{id}/welcome-email` | `temporaryPassword` | `200` con `emailSent`; richiede `ADMIN` e `USER_WRITE` |
| `POST /api/v1/auth/change-password` | `currentPassword`, `newPassword` | `204`, chiusura della sessione corrente e revoca delle altre; richiede autenticazione |

Tutte le POST richiedono CSRF. Il catalogo dei ruoli continua a usare l'API paginata esistente, protetta da `ROLE_READ`. Il frontend carica tutte le pagine e mostra l'assegnazione soltanto quando dispone anche di `USER_ROLE_WRITE`. L'elenco Utenti continua a richiedere `USER_READ`: ADMIN non aggira i permessi espliciti.

La precedente API CRUD `POST /api/v1/users` rimane compatibile con il suo contratto preesistente, ma ora richiede anche `ADMIN`. È distinta dal nuovo flusso: continua a ricevere una password dal chiamante e non invia la mail di benvenuto. Per la creazione gestita descritta in questo report il frontend usa esclusivamente `/users/provision`. La registrazione pubblica esistente non è stata sostituita.

### Salvataggio atomico e password

`UserProvisioningService.create` esegue in una transazione:

1. Normalizzazione dell'e-mail in minuscolo e controllo dei duplicati; il vincolo univoco PostgreSQL protegge anche da richieste concorrenti.
2. Validazione dei riferimenti ai ruoli e deduplicazione degli ID ripetuti.
3. Generazione di 24 byte tramite `SecureRandom`, codificati in Base64 URL-safe: 32 caratteri e 192 bit di entropia.
4. Hash tramite il `PasswordEncoder` dell'applicazione (bcrypt con prefisso Spring), creazione dell'account attivo e impostazione del cambio obbligatorio.
5. Salvataggio delle associazioni `UserRole` insieme all'utente. Un ruolo inesistente non lascia un account creato parzialmente.

La password in chiaro non viene salvata nel database, nelle sessioni o nei log applicativi. La risposta di creazione usa `Cache-Control: no-store`; le normali API di dettaglio non la espongono. Il frontend la conserva soltanto nello stato del componente, senza localStorage o sessionStorage.

`email_verified_at` resta nullo: l'attivazione amministrativa non viene registrata come una verifica e-mail realmente effettuata.

### Invio e reinvio e-mail

Il controller attende che la transazione di creazione sia conclusa, quindi richiama `sendWelcome`. La mail contiene e-mail di accesso, password temporanea, link al login e indicazione del cambio obbligatorio.

L'invio è sincrono, così la schermata può mostrarne subito l'esito. Le eccezioni SMTP restituiscono `emailSent: false`: l'account e i ruoli restano salvati. Nei log viene scritto soltanto il tipo di eccezione, senza corpo della mail, password o dettagli SMTP sensibili. `emailSent: true` significa che il server SMTP ha accettato il messaggio; non certifica la consegna finale alla casella del destinatario.

Il reinvio usa la stessa password temporanea, senza generarne una nuova. Il backend verifica che l'account sia ancora attivo, che il cambio sia ancora obbligatorio e che la password ricevuta corrisponda all'hash attuale. Un lock sulla riga utente serializza invio e modifiche alle credenziali. Una password non più valida produce `409 TEMPORARY_PASSWORD_EXPIRED` e non viene spedita.

Il reinvio è disponibile nella schermata di conferma finché questa rimane aperta. Ricaricare o chiudere la schermata elimina il segreto dalla memoria del browser: non esiste un archivio recuperabile delle password temporanee né una coda persistente di invio. Il messaggio a video avvisa di copiare la password prima di chiudere in caso di errore SMTP. Un errore di rete dopo il commit può rendere incerto l'esito al browser: il form invita a controllare l'elenco prima di ripetere la creazione, e l'e-mail univoca evita account duplicati.

### Cambio obbligatorio e sessioni

`CredentialsVersionFilter` verifica il flag sul database. Finché è impostato consente soltanto:

- `GET /auth/me` e `GET /auth/csrf`;
- `POST /auth/change-password` e `POST /auth/logout`.

Le API di dominio rispondono `403 PASSWORD_CHANGE_REQUIRED`, anche per un nuovo amministratore. Il frontend mostra la schermata di cambio anche se l'utente cambia manualmente rotta.

Il cambio verifica la password corrente, rifiuta una nuova password uguale alla precedente e applica i limiti già usati dal progetto: almeno 12 caratteri e al massimo 72 byte UTF-8. Sotto lock aggiorna l'hash, rimuove il flag e incrementa `credentials_version`. Il controller invalida subito la sessione corrente; il filtro invalida le altre alla richiesta successiva. La vecchia password non consente più l'accesso né il reinvio della mail iniziale.

Le funzioni che gestiscono transazione, generazione, reinvio e revoca delle sessioni hanno commenti esplicativi nel codice.

## Mailpit per i test locali

Mailpit era già presente in `compose.yaml`, con SMTP su `127.0.0.1:1025` e interfaccia su `127.0.0.1:8025`. Non serve un account presso un provider di posta. Senza configurare relay o forwarding, i messaggi restano nel server di test. Riferimenti: [installazione Docker](https://mailpit.axllent.org/docs/install/docker/) e [API Mailpit](https://mailpit.axllent.org/docs/api-v1/).

Da `SecTecBE`:

```powershell
docker compose up -d mailpit postgres
$env:JAVA_HOME = 'C:/Program Files/Java/jdk-25.0.2'
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
$env:MAIL_HOST = 'localhost'
$env:MAIL_PORT = '1025'
$env:MAIL_AUTH = 'false'
$env:MAIL_STARTTLS = 'false'
$env:FRONTEND_BASE_URL = 'http://127.0.0.1:5173'
mvn spring-boot:run '-Dspring-boot.run.profiles=dev'
```

Aprire il frontend, creare un utente con un indirizzo di test e consultare [Mailpit locale](http://localhost:8025). Accedere con la password ricevuta e verificare il cambio obbligatorio.

Per simulare il guasto SMTP: `docker compose stop mailpit`, creare un altro utente, verificare l'avviso; poi `docker compose start mailpit` e premere **Riprova invio e-mail**, lasciando aperta la schermata.

Per un provider reale si useranno le variabili già supportate: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM`, insieme a `FRONTEND_BASE_URL`. Le credenziali vanno nell'ambiente di esecuzione.

## Verifiche e note sul workspace

I test aggiunti in `UserProvisioningTests` coprono creazione e hash, assegnazioni multiple e deduplicate, commit prima di SMTP, errori e reinvio, permessi, CSRF, duplicati, input invalidi, cambio obbligatorio, revoca delle sessioni e consegna SMTP reale a un Mailpit isolato con Testcontainers. Il contenuto della mail viene letto tramite API del container, senza destinatari reali.

I quattro test Playwright aggiunti coprono form, selezione multipla, copia della password, errore SMTP e reinvio, divieto ai non-admin, conflitto e-mail e cambio obbligatorio anche cambiando rotta.

Sono stati inoltre corretti due controlli preesistenti relativi ai ruoli: il backend ora richiede `USER_ROLE_WRITE` anche in creazione/modifica delle associazioni, e il frontend mostra la modifica dei ruoli soltanto agli admin con quel permesso. Il profilo di test è stato completato con l'origine CORS richiesta per avviare il contesto Spring.

In questo checkout mancano i file `.mvn/wrapper/maven-wrapper.properties`: il comando `mvnw.cmd` non può partire. Per le verifiche è stato utilizzato Maven 3.9.9 installato sul PC con JDK 25.0.2.

Le modifiche locali preesistenti agli impianti, al ciclo di registrazione e alla configurazione di sviluppo sono state conservate. Gli esiti finali delle suite sono riportati sotto.

### Esiti finali

| Verifica | Esito |
| --- | --- |
| Suite backend completa, `mvn -q verify` | 63 test eseguiti: 62 passati, 1 failure preesistente nella mappa impianti; nessun errore di esecuzione e nessun test saltato |
| Nuovi test `UserProvisioningTests` | 6/6 passati, incluso SMTP reale con Mailpit e PostgreSQL Testcontainers |
| Frontend, `npm test` | 15/15 passati |
| Frontend, `npm run test:ui` | 69/69 passati su Edge, inclusi i 4 nuovi test |
| Frontend, `npm run build` | Passata; rimane l'avviso Vite relativo al bundle oltre 500 kB |

La failure residua è `InstallationGeolocationTests.mapIncludesAllInstallationsAndOnlyAuthorizedClientNames`, riga 180. Il test richiede che i nomi dei clienti siano nascosti in assenza di `CLIENTE_IMPIANTO_READ`; il metodo `ImpiantoService.map` presente prima dell'intervento controlla soltanto `CLIENTE_READ`. Il risultato contiene quindi “Rossi” quando il test si aspetta che sia assente. Questo controllo della mappa non è stato modificato nell'intervento. Di conseguenza la suite backend completa **non è verde**, anche se tutti i test della nuova feature e le altre 56 verifiche backend passano.

I report Maven dettagliati sono disponibili in `target/surefire-reports/`. Il test SMTP avvia e rimuove un container dedicato: non ha inviato e-mail a destinatari reali.
