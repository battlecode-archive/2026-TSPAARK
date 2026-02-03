# TSPAARK Battlecode 26 or something

Uhh some notes on what versions were submitted I guess?

### Alfa

Created day 1/2 and very spaghetti, explores a random corner of the map and rats pick a random mine to go to to collect cheese.

### Bravo

Rewritten version with cleaner code, relatively the same strategy, though we have combat and lookback micro now (lookback micro makes the bot alternate doing turn-move and move-turn each round to increase its effective view range without strafing, check out Motion.java for that). Has slightly smarter economy and an initial cardinal explore that checks the surrounding area and returns. This was submitted for Sprint 1.

### Charlie

Another major update with even more micro and some comms (just mine locations). Implements rat king formation and did rat king spamming at round 1900 before it was balanced out. Worked pretty well, and did it really fast and efficiently. Submitted for Splint 2.

### Delta

Big update!!! Even more micro, and added symmetry detection and opponent tracking. Kings also move to mines and any time 2 mines are close together a new king will be placed on it. This was the final working submitted bot, submitted for US qualifiers.

### Echo

A convoluted rewrite of exploration, economy, and king creation. Attempted to better use symmetry explore but due to micro issues it just sent all the rats individually to their deaths, as they ended up in 1v5s all the time. Exploration used a weight system but ended up exploring corners again anyway. Economy/choosing mines a bit more complex and may have improved but didn't get tuned. King creation also worked on a weight system, but again ended up just being "put king on mine with the most mines nearby and close to the center of the map" for center control. Changing the macro and making it more complicated made little difference (though new king creation may have fared better than Delta's "dual mine" system on some of those qualifier maps because the mines were very spread out) as our micro was holding us back.

**TL;DR: KISS (Keep It Simple, Stupid).** This bot didn't get submitted because it fared slightly worse in scrimmages and we were averse to submitting a last-minute bot.

### Section 6

**Thanks to everyone who participated and was active in the Discord, open discussions on strategy and other whatnot (like game runners) are a pretty big part of this community!**