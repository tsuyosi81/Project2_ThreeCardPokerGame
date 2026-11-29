# Three Card Poker Protocol

Plain text over a TCP socket, UTF-8.

- **One message per line.** The newline (`\n`) is the boundary between messages.
- **Fields are separated by `|`.** The first field is the message type (not case-sensitive).
- **Card lists use `,`.** A card is its rank followed by its suit letter: `KH` = King of Hearts, `10D` = Ten of Diamonds, `AS` = Ace of Spades. Suits: `C D H S`.
- **Player names** are 1 to 16 letters or numbers, so they can never contain `|` or a newline.
- Free text sent by the server has any `|` or newline replaced, so it is always one field.
- **Money** is whole dollars. Changes are signed: `10` = won $10, `-10` = lost $10.

The server is the only one that knows the deck, the dealer's hand and the rules.
The client sends what the player *wants* to do; the server replies with what *happened*.

## Client → Server

| Message | Meaning | Allowed when | Server replies |
|---|---|---|---|
| `JOIN|Alex` | Join with a name | Once, right after connecting | `WELCOME` + `STATE`, or `ERROR` (`BAD_NAME`, `NAME_TAKEN`) |
| `BET|10|5` | $10 Ante, $5 Pair Plus (`0` = no Pair Plus) | Phase `BETTING` | `CARDS` + `STATE`, or `ERROR` (`INVALID_BET`, `WRONG_PHASE`, `MALFORMED`) |
| `PLAY` | Play (Play bet = Ante) | Phase `DECIDING` | `RESULT` + `STATE`, or `ERROR WRONG_PHASE` |
| `FOLD` | Fold (lose Ante and Pair Plus) | Phase `DECIDING` | `RESULT` + `STATE`, or `ERROR WRONG_PHASE` |
| `NEW_ROUND` | Start the next round | Phase `ROUND_OVER` | `STATE`, or `ERROR WRONG_PHASE` |
| `QUIT` | Leave | Any time | `GOODBYE`, then the server closes the socket |

If the Ante was carried over (the dealer didn't qualify last round), the Ante in `BET` is ignored and the carried Ante is used.

## Server → Client

| Message | Fields | Meaning |
|---|---|---|
| `WELCOME|101|Alex` | client id, name | You joined. The id is unique on this server. |
| `STATE|phase|ante|pairPlus|play|winnings|anteCarried|text` | phase = `BETTING`, `DECIDING` or `ROUND_OVER`; recorded wagers; total winnings; `true`/`false`; a sentence to show | Your current state, sent after every change |
| `CARDS|KH,KS,4D|Pair` | your 3 cards, their hand name | Your cards were dealt. The hand name is worked out by the server. |
| `RESULT|outcome|yourHand|dealerCards|dealerHand|dealerQualified|anteChange|playChange|pairPlusChange|roundTotal|winnings` | outcome = `WIN`, `LOSE`, `TIE`, `FOLDED`, `DEALER_NOT_QUALIFIED` | The round is over. Every number is calculated by the server. The dealer's cards are sent here for the first time. |
| `ERROR|code|text` | see codes below | Your request was refused. Nothing changed. The connection stays open. |
| `GOODBYE|reason` | reason | The server is closing this connection (after `QUIT`, or because the server is stopping). |

### Error codes

| Code | When |
|---|---|
| `MALFORMED` | Empty line, wrong number of fields, or a number that isn't a number |
| `UNKNOWN_COMMAND` | The type isn't one of the six client messages |
| `NOT_JOINED` | Anything other than `JOIN` or `QUIT` before joining |
| `BAD_NAME` | Name isn't 1–16 letters or numbers |
| `NAME_TAKEN` | Another connected player has that name (not case-sensitive) |
| `INVALID_BET` | Ante not $5–$25, or Pair Plus not 0 or $5–$25 |
| `WRONG_PHASE` | The action isn't allowed right now (e.g. `PLAY` before `BET`) |
| `SERVER_ERROR` | Something unexpected went wrong while handling the request |

A bad message never ends the connection or the server; the client just gets an `ERROR`.

## Example session

```
C: JOIN|Alex
S: WELCOME|101|Alex
S: STATE|BETTING|0|0|0|0|false|Welcome, Alex. Place your bets.
C: BET|40|0
S: ERROR|INVALID_BET|Ante must be between $5 and $25.
C: BET|10|5
S: CARDS|KH,KS,4D|Pair
S: STATE|DECIDING|10|5|0|0|false|Your cards are dealt. Play (bet $10 more) or Fold.
C: PLAY
S: RESULT|WIN|Pair|QC,9D,5S|Queen-high|true|10|10|5|25|25
S: STATE|ROUND_OVER|10|5|10|25|false|Round over. Press New Round to play again.
C: NEW_ROUND
S: STATE|BETTING|0|0|0|25|false|New round. Place your bets.
C: QUIT
S: GOODBYE|You left the table.
```
