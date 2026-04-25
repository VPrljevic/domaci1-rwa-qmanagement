# Upravljanje citatima

Java aplikacija zasnovana na soketima sa dva lokalna veb servisa:

- Glavni servis (`localhost:8080`) prikazuje HTML stranicu sa formom za unos citata, citatom dana i sačuvanim citatima.
- Pomoćni servis (`localhost:8081`) izlaže `GET /qod` rutu i vraća JSON odgovor.

Oba servisa koriste `ServerSocket`, a međuservisna komunikacija je realizovana čistim `java.net.Socket` (bez HTTP klijentskih biblioteka).

## Rute

- `GET /quotes` na portu `8080`
- `POST /save-quote` na portu `8080`
- `GET /qod` na portu `8081`

## Pokretanje (Maven, odvojeni procesi)

```powershell
mvn compile
mvn exec:java -Dexec.mainClass="org.exmaple.server.QodServer"
mvn exec:java -Dexec.mainClass="org.exmaple.server.MainServer"
```

Svaku komandu pokreni u posebnom terminal prozoru.

Zatim otvori `http://localhost:8080/quotes`.

## Pokretanje iz IntelliJ-a

1. Otvori `src/main/java/org/exmaple/server/QodServer.java` i pokreni njegovu `main` metodu.
2. Otvori `src/main/java/org/exmaple/server/MainServer.java` i pokreni njegovu `main` metodu.
3. Obe run konfiguracije treba da budu aktivne (`QodServer` na `8081`, `MainServer` na `8080`).

