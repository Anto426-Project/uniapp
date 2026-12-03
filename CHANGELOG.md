## [2.2.4] - 2026-12-03 (build set by CI)

- **Aggiornamento conclusivo di ringraziamento.** UniApp termina il proprio percorso: l’app mostra ora una schermata dedicata per ringraziare tutti gli studenti e gli utenti che l’hanno utilizzata e supportata, con un pulsante diretto per disinstallare l’app dal dispositivo.

## [2.2.3] - 2026-12-02 (build set by CI)

- **Prenotazione esami disabilitata se il questionario OPIS non è compilato.** Incrociato lo stato dei questionari attivi negli appelli e nel dettaglio corso: finché la valutazione obbligatoria non è completata, la prenotazione resta disabilitata (con controllo anche lato repository), viene mostrato il badge dedicato e un pulsante diretto per aprire e compilare il questionario, senza influire sull’annullamento degli appelli già prenotati.
- **UniSDK 2.0.47 consolidato e più stabile.** Eliminato lo stato globale nell’SDK con configurazione per istanza (`UniClientInfo`, `UniEndpoints`, `pushTokenProvider`, `debugLogging`), corretto il timeout OkHttp su Android per i login Sebina fino a 90s, reso atomico e thread-safe il rinnovo del token fuori dal lock `renewalMutex`, aggiunta la protezione del ciclo di vita dopo `close()` e rafforzati i controlli su redirect e dimensione delle foto profilo.
- **Normalizzazione valute, date e parser più affidabile.** Corretto l’arrotondamento dei centesimi negli importi tasse (evitando errori di troncamento floating-point), esteso il supporto ai formati numerici EU/US e alle date senza orario nell’ordinamento e aggiunta la guardia di profondità nei parser JSON.
- **Metadati app, segnalazioni e controllo aggiornamenti gestiti nativamente in UniApp.** Spostati in `uniapp` `AppInfo`, `ProjectInfo` e il loader del manifest di aggiornamento, snellendo le dipendenze dell’SDK e migliorando la separazione dei moduli.

## [2.2.2] - 2026-11-30 (build set by CI)

- **Stabilità della sessione e rinnovo token blindati (`UniSDK 2.0.43`).** Risolta la race condition sulle richieste in parallelo durante la rotazione del token (`isReplacedSessionToken` + attesa automatica del rinnovo in corso), evitata la disconnessione su errori transitori di `rinnovaSessione` o accesso tramite matricola numerica, isolati gli identificativi dispositivo tra build Release e Debug e allineata la versione client inviata a `aggiornaDeviceInfo`.
- **Navigazione e transizioni uniformate per Note di rilascio.** Integrata la schermata Note di rilascio nel flusso standard di `NavDisplay` con transizioni di pagina complete (anche durante l’aggiornamento obbligatorio e con Predictive Back) e corretto il cambio scheda dalla barra inferiore quando le note sono aperte.
- **Liquid Monet SDK aggiornato alla versione `2.0.63`.** Unificati i profili fisici delle animazioni e rifinite le transizioni del lettore documenti Android e della prenotazione trasporti.

## [2.2.1] - 2026-11-30 (build set by CI)

- **Allineamento protocollo UniMol 4.1.1 (`UniSDK 2.0.42`) e questionari rifiniti.** Aggiornato il protocollo client alla versione UniMol `4.1.1` con supporto al nuovo endpoint corsi Moodle e allineato il flusso di compilazione dei questionari: l’ultima domanda è facoltativa, le pagine vuote non vengono più inviate alla conferma, il campo testo libero (`open_text`) si abilita solo quando l’opzione corrispondente è selezionata (svuotandosi alla deselezione) e il salvataggio non dipende più dai dettagli studente.
- **Prenotazione trasporti e notizie migliorate.** Rifinite le schermate di prenotazione navette (selezione tratta, direzione e date) e la resa delle card e dei dettagli notizie, insieme ai relativi test.
- **Visualizzatore documenti e aggiornamenti più puliti.** Estratto lo stato del lettore documenti Android, corretto il contatore singolare «1 pagina», unificati i modelli di build con `UniSDK`, migliorati i messaggi di errore per notifiche e installazione aggiornamenti e aggiunta la simulazione dell’aggiornamento obbligatorio in build debug.
- **Architettura dati, navigazione e dipendenze snellite.** Modularizzati gateway biblioteca, dataset, contratti dati, slot azioni e barra superiore di navigazione, rimossa la sincronizzazione cloud delle preferenze non più usata e aggiornato CameraX alla versione `1.7.0` (con traduzioni allineate in tutte e dieci le lingue).

## [2.2.0] - 2026-11-28 (build set by CI)

- **Migrazione completa alle API native UniMol 4.0.0 (`UniSDK 2.0.41`).** Abbandonate le vecchie API `/3_0` e lo scraping HTML dei trasporti in favore del protocollo nativo `/api/v1` con sessione Bearer, rinnovo automatico del token, streaming progressivo e gestione corretta delle risposte vuote su cancellazione prenotazioni, domande e invio questionari.
- **Nuovo visualizzatore documenti nativo in-app (`Doc Engine SDK 1.0.5`).** Integrato il nuovo motore cross-platform Rust/KMP per aprire direttamente in app PDF e documenti Office (moduli abbonamento, quietanze tasse, avvisi e documenti d’Ateneo) sfruttando i font di sistema su Android e iOS, con condivisione e apertura esterna.
- **Documenti d’Ateneo e Dettaglio Tasse con PagoPA.** Nuova schermata **Documenti** con ricerca in tempo reale, paginazione e ordinamento cronologico per data, e nuova schermata **Dettaglio Tassa** con codice avviso PagoPA copiabile, QR di pagamento, voci di dettaglio e apertura immediata della quietanza PDF.
- **Trasporti rinnovati con Avvisi, Abbonamenti e Biglietto ridisegnato.** Aggiunte le sezioni dedicate per **Avvisi** e **Abbonamenti / Domanda** (con richiesta abbonamento e apertura modulo PDF), ridisegnata la card del biglietto fronte/retro con fermate di salita e arrivo separate, codice biglietto copiabile e rispetto del flag di cancellabilità della corsa.
- **Notifiche Push e preferenze sincronizzate nel cloud.** Nuova schermata **Notifiche Push** nelle Impostazioni per gestire avvisi, promemoria e notifiche di posto liberato sui trasporti con sincronizzazione sul profilo.
- **APK ridotto a ~11,3 MB e scanner QR Android nativo offline.** Sostituito su Android lo scanner ML Kit integrato con **CameraX + ZXing** (funzionante offline e senza Play Services, mantenendo intatta l’interfaccia Liquid Glass) e abilitata la compressione di librerie native e DEX, dimezzando il peso del pacchetto di installazione.
- **Rifiniture UX, Rubrica e Liquid Monet SDK.** Filtrati automaticamente dalla Rubrica i contatti senza email o numero di telefono, allineati i controlli della Home e gli approfondimenti dei corsi, aggiornate le stringhe in tutte e dieci le lingue e integrati i nuovi miglioramenti di **Liquid Monet SDK 2.0.62** (leggibilità adattiva e nuovi componenti `LiquidBanner`, `LiquidSegmentedControl`, `LiquidFloatingToolbar`, `LiquidNumberField`, `LiquidPinPad` e `LiquidTagInput`).
- **Nuovo accesso richiesto.** Per completare la migrazione alle API UniMol 4.0.0, al primo avvio di questa versione UniApp reimposta sessioni, cache e dati locali; i dati sul portale universitario restano invariati.

## [2.1.6] - 2026-11-26 (build set by CI)

- **Statistiche e analisi carriera completamente riprogettate.** Nuova pagina Statistiche modulare con schede **Andamento**, **Simula** e **Obiettivo**, grafici Liquid Monet frameless interattivi (linea, ciambella e barre) e tre sottopagine dedicate per l’andamento temporale esame per esame, la distribuzione dei voti per fascia e l’analisi del peso CFU.
- **Blocchi, righe e card espandibili uniformati in tutta l’app.** Standardizzati altezze, spaziature e componenti condivisi (`UniInsetGroup`, `UniInsetRow`, `UniBentoTile`) su Home, Didattica, Trasporti, Servizi, Biblioteca, Impostazioni e Aggiornamenti, utilizzando direttamente il componente nativo `LiquidExpandableCard` di Liquid Monet.
- **Foto profilo preservata nel Badge digitale.** Risolta la race condition in `AcademicIdentityViewModel` (aggiornamenti non atomici dello stato che azzeravano `photoData` all’apertura) e aggiunto fallback immediato alla cache di `AccountAvatarStore`, così la foto resta sempre visibile nel tesserino anche offline.
- **Versione banner aggiornamenti mai tagliata.** Spostato il padding nel contenitore di misura di `VersionText` e separato il suffisso pre-release (`-debug`, `-beta`, ecc.) in un badge capsule centrato sotto il numero di versione, così la versione hero resta centrata e leggibile senza troncamenti sia nel banner Aggiornamenti che in Info app.
- **Sedi duplicate unificate in Rubrica.** Normalizzati i nomi delle città dei contatti rimuovendo sigle provincia (`(CB)`, `(IS)`), CAP iniziali e differenze di maiuscole, così varianti come «Campobasso» e «Campobasso (CB)» vengono raggruppate in una sola chip con il conteggio corretto.
- **Liquid Monet SDK aggiornato alla versione 2.0.61.** Migrazione delle ultime 17 icone vettoriali locali in `LiquidIcons`, promozione di `LiquidExpressiveHeroFrame` e `LiquidEmptyState` allo standard Material 3 Expressive nell’SDK, nuovi grafici frameless personalizzabili e altezze normalizzate per `LiquidExpandableCard`.

## [2.1.5] - 2026-11-25 (build set by CI)

- **Caricamento a flusso e cache additiva.** Trasformati Notizie, Carriera, Appelli, Trasporti e Area Docente in flussi incrementali non bloccanti (`Flow`), con salvataggio progressivo e merge additivo su Notizie, Presenze e Rubrica così gli elementi già in cache non spariscono mai.
- **Notizie aggiornate quasi in tempo reale.** Ridotto l’intervallo di aggiornamento automatico delle notizie a 2 minuti sulle 4 fonti live (con sincronizzazione periodica degli archivi) mantenendo sempre visibile lo storico salvato.
- **Didattica uniformata alle altre schermate.** Allineata la panoramica Didattica al caricamento progressivo e non bloccante della Home, eliminando la schermata di errore bloccante «Impossibile caricare» quando uno dei dataset secondari fallisce o si è offline.
- **Badge Offline nella barra superiore.** Eliminato il toast di avviso offline che riappariva a ogni cambio pagina e sostituito con un badge dedicato «Offline» con icona `WifiOff` nella barra azioni superiore, aggiornato in tempo reale allo stato della connessione.
- **Avvisi e note informative uniformati.** Introdotto il componente condiviso `UniNotice` basato su `LiquidCard` e pod icona Liquid Glass, applicato in modo uniforme a tutte le schermate con avvisi o note informative (Lingua, Dispositivi connessi, Questionari, Biblioteca, Tasse, Laboratorio colori, Tema e Crediti).

## [2.1.4] - 2026-11-24 (build set by CI)

- **Modalità offline e cache cifrata affidabili.** Ripristino offline della sessione salvata con riattivazione automatica al ritorno della rete, lettura diretta di dati e biglietti dallo storage cifrato e conservazione di dettaglio corsi e presenze in assenza di connessione.
- **Notizie più pulite e leggibili.** Risolti gli a capo anomali nei titoli (normalizzazione spazi Unicode in UniSDK `2.0.38`, separatori invisibili e locale italiano anche con interfaccia in lingue CJK), rimossa la sintassi Markdown grezza dalle anteprime e allineate le card nel carosello della Home.
- **Banner Aggiornamenti e Informazioni rifiniti.** Rimossa l’etichetta in alto e il colore verde quando l’app è aggiornata allineando tutto ai colori del tema attivo, eliminato lo spinner duplicato nell’intestazione e sostituiti gli indicatori circolari con `LiquidCircularProgressIndicator` di Liquid Monet.
- **Card espandibili Liquid Monet in Presenze.** Sostituite le card espandibili personalizzate con il componente nativo `LiquidExpandableCard` di Liquid Monet, allineando animazioni, spaziatura e fisiche al resto dell’app.

## [2.1.3] - 2026-11-24 (build set by CI)

- **Logo Apple Spark U ricentrato otticamente.** Corretto l’allineamento del marchio su tutte le icone Android (adattive, Monet e legacy), iOS (Default, Dark e Tinted), logo procedurale interno nei badge e asset web/store.
- **Sito ufficiale rinnovato.** Aggiornata la vetrina con fisica fluida, temi chiaro/scuro, galleria di 64 schermate con lightbox studio, selettore tema compatto su mobile e sezione download unificata.

## [2.1.2] - 2026-11-23 (build set by CI)

- **Nuova identità visiva Apple Spark U.** Aggiornate le icone dell’app su Android (adattive e Monet), iOS (Default, Dark e Tinted), logo procedurale interno e favicon del sito.
- **Scanner QR Liquid Monet personalizzato.** Sostituita l’interfaccia predefinita dello scanner presenze con un mirino animato Liquid Glass con angoli Monet, raggio di scansione, toggle torcia, schermata permessi nativa e stato di elaborazione dedicato.
- **Dettaglio insegnamenti completamente rinnovato.** Nuova pagina unica scorrevole con docenti normalizzati, collegamento diretto al Course Catalogue CINECA e sezioni del programma espandibili con supporto a descrittori di Dublino, moduli CFU, tabelle e bibliografie.
- **Avvio e caricamento più rapidi.** Introdotta una strategia di precaricamento dati a 3 livelli di priorità con corsia in background limitata, per aprire subito le schermate principali senza rallentamenti.
- **Aggiornamenti, Sblocco e Navigazione rifiniti.** Migliorati margini e spaziature in Sblocco/PIN, corretti i margini inferiori quando la barra di navigazione è nascosta e mantenuto sempre visibile il Changelog durante gli aggiornamenti obbligatori.
- **SDK aggiornati e codice snellito.** Aggiornati Liquid Monet `2.0.56` e UniSDK `2.0.37` (titoli reali degli insegnamenti e URL Course Catalogue), unificato `commonMain` e rimosse oltre 400 stringhe inutilizzate su tutte e dieci le lingue.

## [2.1.1] - 2026-11-22 (build set by CI)

- **Dettaglio insegnamenti arricchito.** Programma, prerequisiti e descrizioni dei corsi ora supportano formattazione HTML e Markdown con titoli, elenchi ed enfasi per una lettura più ordinata.
- **Banner aggiornamenti rifinito.** Migliorate le transizioni di stato e gli indicatori di verifica, con barra di avanzamento fluida di Liquid Monet allineata al colore d’accento del tema.
- **Impostazioni, Informazioni e Aggiornamenti uniformati.** Righe compatte di altezza uniforme con etichette e sottotitoli ridotti su una sola riga in tutte e dieci le lingue. In Impostazioni la voce Aggiornamenti mostra sempre la versione installata lasciando l’avviso al badge «Nuovo», e i Dispositivi connessi si aggiornano automaticamente all’apertura.
- **Simulatore voti e Carriera allineati.** Allineato il limite del bonus punti laurea nel simulatore e uniformati colori e badge degli esami superati nel libretto.
- **Architettura dati e navigazione modulari.** Suddivisi gateway dati, builder dei contratti e instradamento delle schermate in moduli dedicati per dominio funzionale, mantenendo invariate tutte le funzioni dell’app.

## [2.1.0] - 2026-11-22 (build set by CI)

- **Tema Studio completamente ridisegnato.** La schermata Tema è ora organizzata in tre schede (**Stile**, **Effetti** e **Interfaccia**) con intestazione dal vivo dei token Monet, menu a tendina per sfondo Liquid e qualità ottica, controllo della velocità di animazione dello sfondo e **Orbital Pulse** impostato come nuovo sfondo predefinito in cima all’elenco.
- **Color Lab di nuova generazione.** Ridisegnato con le schede **Spettro**, **Regolazione** (HSB e RGB) e **Preset** (UniApp, Vibranti, Pastello, Eleganti), anteprima dal vivo della palette Monet (Primario, Superficie, Secondario, Terziario), convalida del codice HEX, cronologia dei colori recenti, tinta casuale armoniosa e ripristino rapido.
- **Barra di navigazione e animazioni personalizzabili.** Nelle impostazioni Tema puoi attivare o nascondere le etichette della barra, nasconderla allo scorrimento, scegliere le transizioni tra pagine (scorrimento orizzontale predefinito, con anteprima interattiva) e configurare l’apparizione animata delle sezioni (disattivata di default, con anteprima e tasto Riproduci). Disabilitato lo swipe laterale tra schede, ripristinato lo scorrimento fluido nelle Notizie e integrata la transizione standard di navigazione per il Changelog.
- **Prenotazione Trasporti rinnovata.** Nuova schermata con selettore a schede per la direzione (Andata, Ritorno, A/R), anteprima di tratte e fermate, pass riepilogativo delle corse garantite e calendario `LiquidDatePicker` con filtro sui giorni prenotabili, evidenziazione delle corse già prenotate e selezione multipla.
- **Prenotazione spazi Biblioteca aggiornata.** Migrata la prenotazione dei posti in Biblioteca ai selettori `LiquidSelect` e alle caselle `LiquidCheckbox` di Liquid Monet, per scegliere con maggiore chiarezza tipologia, sede, risorsa e fasce orarie.
- **Didattica, Voti, Carriera e Badge.** Aggiunti gli scenari sui CFU rimanenti con voto di laurea stimato per fascia di media, migliorato il layout delle metriche reali in Voti e centrati i controlli nell’Obiettivo di laurea. In Carriera il filtro predefinito è ora «Tutti»; rimossi la hero card ridondante nello Storico esami, i riquadri duplicati in Statistiche e il codice a barre superfluo dal Badge accademico.
- **Dispositivi connessi, Account e Sicurezza.** Ripristinato il pulsante «Disconnetti tutti» nella barra superiore dei Dispositivi connessi, migliorata l’identificazione dei dispositivi e introdotta la revoca lato server di sessioni e ticket alla disconnessione o rimozione di un account. Rafforzata la sicurezza con riaccesso protetto obbligatorio per gli account con PIN/biometria, disabilitazione di backup e traffico in chiaro su Android (`allowBackup=false`, `usesCleartextTraffic=false`) e gestione accurata di annullamento e mancata configurazione della biometria su iOS.
- **Informazioni app e localizzazione completa in dieci lingue.** Snellite Informazioni app e Aggiornamenti con indicatore «Novità» allineato al banner di aggiornamento. Tradotti in tutte e dieci le lingue il calendario e le date dei trasporti, i nuovi errori del portale, i controlli di Tema/Color Lab e i toast delle notifiche, sincronizzati con la lingua attiva nell’app anche in background (Android 13+) e mantenuti visibili durante i cambi di schermata.
- **Nuova architettura dati, pulizia codice e compatibilità iOS.** Consolidato l’intero livello dati nei motori unificati `UniGateway`, `UniCacheEngine`, `UniRepository` e contratti account, rimosso il codice inutilizzato e spostati tutti i componenti UI dalle schermate nei rispettivi package `components/`. Risolti i problemi di compilazione e dipendenze su iOS (`NewsContentFormatter` e migrazione a `androidx.lifecycle` `2.11.1`).
- **SDK ed Ecosistema aggiornati.** Aggiornati **Liquid Monet** `2.0.55` (`LiquidDatePicker` nativo con filtri e multi-selezione, animazioni di caricamento/shimmer e predictive back migliorati), **UniSDK** `2.0.36` (revoca sessioni, dispositivi connessi, estrazione piano di studi/docenti più robusta, rete Android ottimizzata e logging nativo) e toolchain `AGP 9.5.2`.

## [2.0.21] - 2026-11-20 (build set by CI)

- **Voti e simulazioni.** I grafici della carriera sono più chiari e interattivi. Gli esami simulati si salvano sul dispositivo per la carriera selezionata, così puoi riprendere le tue proiezioni alla prossima apertura.
- **Notizie da leggere e condividere.** Le notizie dell’Ateneo mostrano le immagini disponibili e un testo organizzato in paragrafi. Dal dettaglio puoi aprire la fonte o condividere la notizia.
- **Accesso e account ripensati.** La protezione dell’app usa un PIN di sei cifre. Gli account salvati mostrano nome, matricola e corso in una lista più compatta. Le conferme di uscita e revoca sono più leggibili e «Disconnetti tutti» compare quando ci sono altre sessioni caricate.
- **Le novità sono sempre raggiungibili.** La nuova scheda degli aggiornamenti mostra versione e canale. Puoi aprire le note di rilascio prima di accedere o dalla schermata di un aggiornamento obbligatorio.
- **Carriera e presenze.** È più facile consultare gli esami per anno accademico e leggere i dettagli delle presenze. Lo scanner QR si apre direttamente da Presenze. Il badge universitario ha un nuovo disegno.
- **Prenotazioni dei trasporti.** Le corse prenotate sono raggruppate per data e ogni riga apre il dettaglio. È stata rivista la presentazione del titolo di viaggio e del suo codice.
- **Testi localizzati in tutte e dieci le lingue.** Aggiornate le etichette delle Impostazioni, le descrizioni degli SDK e i messaggi di accesso e aggiornamento. I messaggi di conferma restano visibili durante i cambi di schermata.
- **Dopo l’aggiornamento accedi di nuovo.** UniApp reimposta gli account salvati, le sessioni, le preferenze e i dati memorizzati sul dispositivo. I dati sul portale universitario restano disponibili.

## [2.0.20] - 2026-11-19 (build set by CI)

- **Rinnovata l’interfaccia utente.** Dalla Home a Didattica, Trasporti, Rubrica e Impostazioni, le schermate sono state ridisegnate per mettere in risalto le azioni di ogni giorno. La nuova Home riunisce profilo e riepilogo della carriera, mette in evidenza appelli e scadenze e lascia spazio alle tue scorciatoie preferite e a un carosello di notizie da sfogliare.
- Dal **Libretto** passi dagli esami sostenuti al Piano di studi con un tocco. **Appelli** riunisce le prenotazioni e lo Storico. In **Voti** trovi anche Statistiche e puoi passare dall’andamento reale della carriera alle proiezioni degli esami che scegli di simulare.
- In **Trasporti** puoi filtrare le prenotazioni per andata e ritorno. Ogni prenotazione ha una card animata che apre il dettaglio al tocco. Sono state rimosse le pagine del catalogo e del titolo di viaggio. In **Rubrica** la ricerca parte da tutti i contatti e puoi restringerla alla categoria che ti interessa.
- **Il tema si adatta al tuo stile.** Aurora, Mesh, Orbital e Radiant sono stati ridisegnati. Nell’anteprima puoi provare la tua tinta, anche in modalità chiara, e regolare l’intensità del vetro e il movimento dello sfondo. Le card interattive seguono il trascinamento in ogni direzione e l’indicatore delle schede resta visibile durante il cambio.
- Corretto il crash all’apertura di **Tema** su Android. I cursori di personalizzazione funzionano con Material 3 Expressive.
- Rinnovate le pagine di **Informazioni app**, **Progetto**, **Aggiornamenti** e **Changelog**. Ognuna ha il proprio spazio, dalle informazioni sulla versione alle novità dell’ultimo aggiornamento.
- **Dieci lingue** tra cui scegliere nelle Impostazioni. UniApp ricorda la tua scelta al prossimo avvio.
- Quando una **sessione** è confermata inattiva, UniApp la dimentica e ti chiede di accedere di nuovo. Le correzioni per le disconnessioni ripetute sono ancora in verifica nell’uso quotidiano.
- La **Biblioteca** è temporaneamente disattivata. Su Android è stata migliorata la compatibilità con i dispositivi che usano pagine di memoria da 16 KB.

## [2.0.15] - 2026-10-08 (build set by CI)

- UniSDK aggiornato alla release 1.0.25: 131 codici di errore stabili dichiarati in un unico file nell’SDK, con messaggi localizzati nell’app. La dipendenza mobile usa i binari pubblicati; il desktop compila la stessa revisione fissata come 1.0.25-desktop.1.
- Ripristinata la rotazione 3D delle card hero e del banner generico tramite Liquid Monet, rispettando Riduci movimento.
- Build e deploy separati per Android, iOS, Windows, Linux e macOS; Linux comprende Debian/Ubuntu e Arch. Avvio esplicito dei publisher, pubblicazione solo di build riuscite e indice dei download per piattaforma sul sito.
- In Tema, unica sezione per sfondo Liquid, fisica e animazioni tra pagine: selettore per gli otto preset animati dell'SDK, con Dissolvenza orizzontale predefinita; preferenze persistenti e verso coerente per navigazione e ritorno indietro. Il controllo globale Riduci movimento gestisce la disattivazione, senza un secondo interruttore per le pagine.
- Liquid Monet aggiornato alla versione 2.0.36; SDK desktop compilato dalla stessa revisione con versione 2.0.36-desktop.1.
- Unica transizione dell'SDK nel contenitore generale per pagine, sottopagine e ritorno indietro; cambi di sessione immediati e movimento ridotto gestito dall'SDK.
- Rimosse le animazioni locali e gli ingressi delle singole sezioni; l'indicatore di verifica aggiornamenti usa il componente dell'SDK. Aggiunto un controllo che impedisce nuovi preset o animazioni nelle schermate.
- Allineata la dipendenza Material3 Android alla pubblicazione multiplatform usata dall'SDK.
- Il download degli SDK verifica anche i documenti di licenza dichiarati nel manifest dei nuovi archivi, mantenendo i controlli sui checksum e sui file inattesi.

## [2.0.15-desktop.1] - 2026-10-07

- Launcher desktop aggiornato alla versione 2.0.15, con gli stessi preset Liquid Monet e la stessa transizione condivisa dell'app mobile.
- Pacchetti desktop Linux, Windows e macOS prodotti dalla build indipendente della piattaforma.

## [2.0.14-desktop.1] - 2026-10-04

- Launcher desktop JVM per Linux, Windows e macOS, con storage cifrato nel portachiavi nativo e importazione QR/barcode da immagine.
- SDK desktop compilati localmente da revisioni fissate, con versioni esplicite e checksum verificati; rimosse le release SDK desktop e gli allegati sdk-binaries dalle release dell'app.
- Workflow desktop con test e pacchetti Debian/Ubuntu, Arch Linux (.pkg.tar.zst), Windows e macOS, selezionabili singolarmente.
- Build e pubblicazione indipendenti per Android, iOS e PC; Build All avvia i workflow specifici. Una sola versione per piattaforma: Android release firmata quando la chiave è disponibile, altrimenti unsigned. Gli aggiornamenti Android continuano a usare le release firmate ufficialmente.

## [2.0.14] - 2026-09-29 (build set by CI)

- **Avvio e Sblocco**: il navigatore mostra il caricamento finché la sessione non è risolta e apre solo la destinazione consentita; la schermata di sblocco appare solo per gli account protetti, con password UniApp e pulsante per richiamare l'autenticazione del dispositivo senza prompt automatico. “Usa un altro account” apre il login.
- **Login**: il passaggio alle schermate dell’account non lascia visibile per un istante il fondo scuro dell’app.
- **Caricamenti**: una richiesta dati interrotta termina con un errore recuperabile e viene ritentata, senza lasciare le sezioni in caricamento continuo.
- **Account**: il cambio sessione mantiene separati identità, credenziali, carriere e dati salvati anche quando il login autentica un account diverso da quello in attesa di riaccesso; l'elenco carriere temporaneo appartiene al solo login che lo ha generato. La carriera restituita dal portale viene verificata prima di attivarla e i profili con identificativi incompleti non vengono più uniti per somiglianza.
- **Sessioni e dati**: un solo gestore della sessione attiva e un archivio dati per account e carriera; rimossi i componenti che inoltravano soltanto le chiamate. Durante il cambio il navigatore mostra il caricamento e interrompe le richieste del profilo precedente. Il gestore del cambio account resta attivo quando Login o Impostazioni vengono chiuse, così l'attivazione può completarsi.
- **Nuovo accesso richiesto**: account, credenziali, ticket, preferenze e cache locali vengono cancellati una sola volta al primo avvio di questa build. Nessun vecchio ticket o profilo viene convertito.
- **UniSDK 1.0.23**: identità della carriera docente basata sugli ID del portale e completamento della selezione quando il portale richiede una seconda risposta di autenticazione.
- **Identità**: rimossa la sostituzione del nome e della foto degli account reali con quelli dell'autore del progetto.
- **Prenotazioni Trasporti**: il calendario mostra il mese intero, ma permette di scegliere solo i giorni feriali da domani fino a 15 giorni. Le corse già prenotate restano visibili e non selezionabili; dopo una prenotazione la disponibilità si aggiorna subito. Rinnovate le card di selezione della direzione.
- **Biglietti**: il pulsante per annullare la corsa rifrange il contenuto sottostante; aggiornata la resa del codice a barre.
- **Area Docente**: card e sezioni con altezze più coerenti, metriche bilanciate e icone dedicate.
- **Badge Accademico**: nuova grafica del codice a barre con cornice Monet e stato attivo.
- **Home e Temi**: card notizie più compatte e selettore del motore grafico aggiornato.
- **Carriere**: cambio profilo disponibile dalla barra superiore delle sezioni principali, con gestione dell'elenco delle carriere restituito dal portale. Il cambio mostra l'attesa e segnala il motivo del rifiuto invece di chiudersi senza feedback.
- **Informazioni**: corretto l'allineamento della versione e del nome dell'app nel banner.
- Icone dell'app aggiornate e variante di sviluppo separata dalla versione installata.

## [2.0.13] - 2026-09-27 (build set by CI)

- Notizie più fluide: feed preparato una sola volta, card Home di altezza stabile e dettaglio formattato con link alla fonte.
- Cache e navigazione separate per account e profilo; consenso notifiche associato all’account attivo.
- Banner Info app e Aggiornamenti più leggibili; verifica del pacchetto collegata allo stato reale dell’updater.
- Storage locale reimpostato una sola volta per questa migrazione, con avviso da confermare all’apertura. Sarà necessario accedere di nuovo.
- Liquid Monet 2.0.32 e UniSDK 1.0.18; log trasporti senza contenuti delle risposte del portale.

## [2.0.12] - 2026-09-25 (build set by CI)

- Rubrica con numeri e dettagli completi, notizie filtrate per fonte e card Home uniformate.
- Badge accademico con un'unica tessera e barcode integrato; valore del biglietto più leggibile sotto le barre.
- Prenotazioni navetta consentite solo nei feriali da domani a 15 giorni; selezioni multiple e andata/ritorno inviate come corse separate, con esito parziale visibile.
- Tratte normalizzate nel UniSDK: andata prima del ritorno e percorso del ritorno mostrato in direzione inversa in elenco, dettaglio e riepilogo.
- Il toggle biometrico torna allo stato precedente se la conferma viene annullata; l'attivazione viene mostrata solo dopo il salvataggio riuscito.
- Migliorata la gestione del task Android quando l'app viene riaperta dal launcher o da una notifica.

## [2.0.11] - 2026-09-25 (build set by CI)

- Il codice a barre del biglietto mostra il valore sotto le barre; rimossa la vista digitale duplicata sotto la tessera.

## [2.0.10] - 2026-09-25 (build set by CI)

- Biglietti salvati e disponibili offline anche se il portale risponde con errori o elenchi incompleti.
- Dati del viaggio corretti e prenotazioni ordinate per data e ora.
- Rimosso il collegamento ridondante al biglietto ufficiale dal dettaglio.

## [2.0.9] - 2026-09-23 (build set by CI)

- Riprogettata la schermata di prenotazione corse con selezione direzione in card tematiche e pass di riepilogo con posto garantito.
- Rinnovata la vista del biglietto originale e dei codici QR con contenitori LiquidSheet compatti ad altezza ridotta.
- Aggiunte azioni rapide (email e chiamata) nella scheda contatto e migliorata la navigazione alla rubrica dalla schermata corso.
- Armonizzata la spaziatura delle card notizie con il design system Liquid Monet.

## [2.0.8] - 2026-09-15 (build set by CI)

- Corretti gli angoli della cornice del QR del badge, mantenendo dimensioni e leggibilità del codice.
- Rubrica completa con tutti i numeri di telefono, indirizzo ed edificio separati e azioni email e chiamata.
- Corretti ricerca, selezione degli omonimi e contatti senza sede; aggiornato UniSDK per preservare tutti i dati della rubrica.

## [2.0.7] - 2026-09-13 (build set by CI)

- Badge accademico rinnovato con trama grafica, cornice colorata e QR artistico arrotondato.
- Rimosso il contenuto testuale del QR dalla card del badge.
- Recupero del QR accademico anche per le sessioni già salvate, con UniSDK 1.0.11.

## [2.0.6] - 2026-09-13 (build set by CI)

### Trasporti e Biglietti
- Aggiunto il salvataggio offline, il caching e l'ispezione ad alta definizione per i biglietti del trasporto universitario.
- Supporto alla decodifica automatica dei codici a barre dai biglietti originali con passaggio fluido tra vista digitale e immagine originale.

### Badge e Codici
- Introdotto motore cross-platform per la generazione e decodifica di codici QR e a barre (Code 128, QR) conforme agli standard.
- Integrata la generazione dinamica e fedele del QR code per il badge accademico dello studente.

### SDK ed Ecosistema
- Aggiornato SDK Liquid Monet alla versione 1.0.13 e SDK UniSDK alla 1.0.10.

## [2.0.5] - 2026-09-13 (build set by CI)

### UI e Didattica
- Riprogettata la schermata di dettaglio del corso con collegamento ai dati accademici reali: Settore Scientifico Disciplinare (SSD), tipologia attività, lingua, crediti CFU, prerequisiti, obiettivi formativi e programma esteso.
- Aggiunta la scheda docente con contatti ufficiali, recapiti, orari di ricevimento, sede di dipartimento e navigazione rapida al profilo del professore.
- Visualizzazione completa degli esami nel libretto universitario, compresi tirocini, idoneità linguistiche e giudizi (con indicatori dedicati "Idoneo", "Superato", "Approvato").
- Allineato il grafico di simulazione e distribuzione dei crediti CFU nella schermata Voti con lo stile e l'istogramma delle statistiche di carriera.

### Servizi e Presenze
- Riorganizzata la schermata Servizi con griglie bilanciate e speculari (4 servizi principali in griglia 2x2 e 6 portali universitari in griglia 3x2).
- Rimosso il titolo ridondante "Servizi principali" e aggiunti distanziatori ottici per evitare sovrapposizioni con la barra di navigazione fluttuante.
- Rinnovata l'esperienza di registrazione delle presenze: sostituito il dialog con il componente standard `LiquidDialog` dell'SDK e integrato lo scanner QR a schermo intero.
- Riorganizzati i pulsanti di convalida e chiusura in orientamento verticale per evitare troncamenti di testo.
- Rimosso il badge "Live aula" superfluo dalle attività.

### Design e Temi Liquid Monet
- Eliminati i colori scuri e le sfumature cupe dal Color Lab e dalla personalizzazione dei temi in favore di tonalità luminose ed espressive Monet.
- Aggiunto il supporto per l'inserimento manuale e l'incolla da appunti di codici colore esadecimali (HEX).
- Rimosso l'elenco delle note di rilascio (changelog) dal foglio di notifica aggiornamenti dell'app per una schermata di avviso più pulita e diretta.

### Infrastruttura e Compilazione
- Aggiornato Android Gradle Plugin ad AGP 9.4.0 e allineato Gradle Wrapper a 9.7.1 su tutti i moduli dell'ecosistema.
- Introdotto il supporto automatico alle build composite (`includeBuild`) per la risoluzione e il debug immediato degli SDK locali.


## [2.0.4] - 2026-09-11 (build set by CI)

### UI e funzionalità App
- Semplificata la conferma password nelle impostazioni dell'app con il pulsante "Conferma".
- Riorganizzato il banner informativo dell'app con versione, build e accesso rapido alle note di rilascio.
- Introdotto il nuovo selettore rapido degli account con card profilo dedicata e gestione avatar.
- Riprogettati i banner di aggiornamento con hero header coerente e feedback di avanzamento.
- Armonizzato lo stile grafico delle card notizie nella schermata principale con il design Liquid.

### CI / Build infrastruttura
- Il `versionCode` Android usa `uniapp.versionCodeBase + GITHUB_RUN_NUMBER` (base attuale: 1000), eliminando il bump manuale e mantenendo la progressione rispetto alle vecchie build.
- I 4 SDK pubblicano AAR Android ottimizzati con R8, metadati KMP e KLIB iOS su **GitHub Packages** e come archivio Maven nelle **GitHub Releases**, ad ogni push sul rispettivo branch principale, con versione `1.0.<run_number>`.
- UniApp scarica le Release SDK con autenticazione anche per gli allegati privati, verifica gli hash e risolve le versioni esatte da un repository Maven locale. Versioni e revisioni vengono conservate con l'artefatto della build. Rimossi i submodule e i composite build degli SDK.
- Le classi offuscate di ogni SDK usano uno spazio di nomi distinto per evitare collisioni nell'APK; il resolver verifica anche l'assenza di classi duplicate prima di aggiornare la cache.
- Eliminato il workflow ridondante `build-shared-libs.yml`; le build Android e iOS restano manuali e riusano i binari SDK già compilati.
- `publish-build.yml`: aggiunto controllo di progressione del `versionCode` — rifiuta la pubblicazione se il codice dell'APK in arrivo è ≤ all'ultimo pubblicato.
- `bump_version.py`: non modifica più il `versionCode` nel gradle (ora gestito dal CI); aggiorna solo `versionName` e `update-config.json`.

### Refactor data layer
- Introdotto `UniAppDataCoordinator` e il sistema `UniAppDataRequest`/`UniAppDataSnapshot`: pipeline reattiva strutturata che sostituisce i blocchi `coroutineScope + async` sparsi nei ViewModel.
- `UniAppCachePolicies` estratto in file dedicato; il controllo dell'età della cache corretto in `0 until` (limite superiore esclusivo).
- Aggiunto flag `fallbackToStaleCache` su `SessionUniAppDataSource` — disabilitato per i coordinator UI per evitare che dati corrotti o scaduti vengano serviti silenziosamente.
- `AccountAvatarStore` e `ApplicationImageStore` introdotti per la condivisione dei ritratti tra account e il caching cross-account delle immagini.
- `UniLocalDataStore`: locking a granularità per-chiave al posto di un unico mutex globale; aggiunto `invalidateAccount` per la pulizia della sessione.
- `ProjectDataStore` estratto; chiave cache `GitHubProject` aggiunta a `UniAppDataKeys`.
- Tutti i ViewModel migrati al pattern `observe` tramite `UniAppDataCoordinator`.
- `AppSessionController`: pulizia dello scope lifecycle alla chiusura della sessione.
- Aggiunti test unitari completi: `AccountAvatarStoreTest`, `ApplicationImageStoreTest`, `ApplicationStorageTest`, `UniAppDataCoordinatorTest`, `StorageTestFactory`.

## [2.0.2] - 2026-09-08 (build 202)

- Corretto il crash della home quando non sono disponibili notizie.
- Ripristinati i test Android prima della pubblicazione.
