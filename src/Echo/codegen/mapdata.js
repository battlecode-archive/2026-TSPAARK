const visionFringe = [
    [-5, 0],
    [-4, -3],
    [-4, -2],
    [-4, -1],
    [-4, 0],
    [-4, 1],
    [-4, 2],
    [-4, 3],
    [-3, 3],
    [5, 0],
    [4, -3],
    [4, -2],
    [4, -1],
    [4, 0],
    [4, 1],
    [4, 2],
    [4, 3],
    [3, -3],
    [0, 5],
    [-3, 4],
    [-2, 4],
    [-1, 4],
    [0, 4],
    [1, 4],
    [2, 4],
    [3, 4],
    [3, 3],
    [0, -5],
    [-3, -4],
    [-2, -4],
    [-1, -4],
    [0, -4],
    [1, -4],
    [2, -4],
    [3, -4],
    [-3, -3],
];

switch (process.argv[2]) {
    case '0': {
        const parts = [];
        for (const [dx, dy] of visionFringe) {
            parts.push(`if (G.rc.canSenseLocation(loc = G.me.translate(${dx}, ${dy}))) {
    G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
    if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
    POI.explored[loc.y] |= 0b1L << loc.x;
    POI.seenLocs.add(loc);
    POI.exploredArea++;
}`);
        }
        console.log(`MapLocation loc; MapInfo info;\n${parts.join('\n')}`);
        break;
    }
    case '1': {
        const parts = [];
        for (let i = 21; i >= 0; i--) {
            parts.push(`case ${i + 1}:
    G.mapData[(loc = G.visibleMapInfos[${i}].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[${i}];
    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
    POI.explored[loc.y] |= 0b1L << loc.x;
    POI.seenLocs.add(loc);
    POI.exploredArea++;`);
        }
        console.log(`MapLocation loc; MapInfo info;\nswitch (G.visibleMapInfos.length) {\n${parts.join('\n')}\n}`)
        break;
    }
    default:
        console.error('buh enter number argument');
}