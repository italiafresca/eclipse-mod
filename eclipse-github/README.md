# Eclipse

Una mod Fabric per Minecraft **1.21.11** che fa una cosa sola: un'eclissi solare, fatta bene.

Un comando e la luna compare in cielo, attraversa lentamente il sole fino a coprirlo del tutto,
il mondo si oscura in modo continuo e le stelle escono. Poi tutto torna come prima.

![Totalità](screenshots/eclipse_t0600.png)

_Totalità: la luna vanilla davanti al sole, l'alone dello sprite del sole come corona, stelle fuori._

## Vanilla al 100%

La mod **non aggiunge nessuna texture e nessuno shader**. Il jar non contiene un solo pixel:
sole e luna sono gli sprite vanilla presi dall'atlas `minecraft:celestials`, e l'oscuramento passa
per gli stessi valori d'ambiente che Minecraft usa già per il ciclo giorno/notte.

Come è ottenuta l'eclissi con soli asset vanilla:

- La luna è disegnata come due quad, entrambi con sprite vanilla. Prima `moon/new_moon` intero in
  additivo, esattamente come fa vanilla: il suo nucleo è quasi nero, quindi in additivo resta solo
  l'alone azzurro. Poi il nucleo di `moon/full_moon` in alpha blending, così copre davvero quello
  che ha dietro.
- La faccia della luna è **attenuata**, non annerita. L'occlusione dipende dall'alpha, non dal
  colore, quindi la luminosità è libera: tenendola attorno al 40–85% i crateri che Minecraft
  disegna sulla luna restano leggibili e si capisce subito che è la luna. Parte chiara mentre si
  avvicina e si scurisce man mano che entra sul sole — che è anche più o meno quello che succede
  davvero, visto che la faccia illuminata si gira dall'altra parte. Non arriva mai al nero: il
  cielo in totalità è più scuro di un quadrato nero, quindi una luna nera leggerebbe come un buco.
- Il sole resta intatto per tutte le fasi parziali, così la luna se lo mangia geometricamente.
  Solo quando il nucleo è ormai coperto la sua alpha scende, il che spegne il bagliore diurno e
  lascia l'alone dello sprite stesso come corona attorno alla luna nera.
- La luna è disegnata più grande di quella vanilla. Non è una scelta estetica: la luna di
  Minecraft è **più piccola** del sole (5 unità contro 7.5), quindi da sola non potrebbe mai
  coprirlo. È portata a 1.12 volte il sole, il minimo perché la totalità duri.

## Fluidità

Tutto è valutato sul *partial tick*, non sul tick, quindi l'animazione gira alla frequenza dei
frame e non a 20 Hz:

- Il movimento della luna è C1 continuo: decelerazione costante in entrata, deriva a velocità
  costante durante la totalità, uscita speculare, con le velocità raccordate a entrambe le
  giunzioni. Non si vede mai un cambio di marcia.
- La copertura è l'area di sovrapposizione esatta fra i due quadrati, non un'approssimazione.
- La luce ambientale è ricalcolata **ogni frame** invece che ogni tick, altrimenti la
  luminosità del mondo scenderebbe a scatti 20 volte al secondo.
- `/eclipse stop` non taglia né inverte niente: comprime il tempo che resta partendo esattamente
  dalla velocità che la luna aveva già.

## Comandi

Serve permesso da gamemaster (op livello 2). `/eclissi` è un alias di `/eclipse`.

```
/eclipse start
/eclipse start <durata>
/eclipse start <durata> <totalita>
/eclipse stop
/eclipse status
```

Durate in secondi. Il default è `/eclipse start 150 30`: due minuti e mezzo in tutto, di cui
trenta secondi di totalità.

L'eclissi è per dimensione ed è gestita dal server: parte da un solo pacchetto e ogni client
ricostruisce la stessa curva in locale, quindi tutti vedono esattamente la stessa cosa senza
traffico continuo. Chi entra a eclissi già iniziata la riceve al join.

## Installazione

Serve la mod **sia sul server che su tutti i client** che devono vederla, più
[Fabric API](https://modrinth.com/mod/fabric-api).

```
build/libs/eclipse-1.1.0.jar
```

## Build

```bash
./gradlew build
```

## Licenza

MIT — vedi [LICENSE](LICENSE).

La mod non ridistribuisce nessun asset di Minecraft: il jar non contiene texture, suoni o codice
Mojang. Usa gli sprite vanilla a runtime, prendendoli dal gioco già installato.
