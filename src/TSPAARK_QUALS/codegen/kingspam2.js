const locations = [
    [-1, -1],
    [-1, 0],
    [-1, 1],
    [0, -1],
    [0, 0],
    [0, 1],
    [1, -1],
    [1, 0],
    [1, 1],
];
const parts = [];
function append(...coords) {
    const [x, y] = coords; // peak
    // m + y * w + x (translated location)
    // G.rc.onTheMap(G.me.translate(x, y)) (on the map)
    // we DO have to worry about null here
    // G.mapData[].isWall() (wall thing)
    // remove all relevant locations
    const sections = [`(!G.rc.onTheMap(G.me.translate(${x}, ${y})) || (G.mapData[(i = m${y != 0 ? ` + ${y} * w` : ''}${x != 0 ? ` + ${x}` : ''})] != null && G.mapData[i].isWall()))`];
    for (const [dx, dy] of locations) {
        // offset locs by 3 to avoid negative map positions (MapLocationSet borks)
        // remove || true because remove doesnt always return true buh
        if (Math.max(Math.abs(dx - x), Math.abs(dy - y)) <= 1) sections.push(`(locs.remove(${dx + 1}, ${dy + 1}) || true)`);
    }
    sections.push('false');
    if (sections.length > 2)
        parts.push(`(${sections.join(' && ')})`);
}
for (let y = 0; y < 5; y++) {
    for (let x = 0; x < 5; x++) {
        append(x - 2, y - 2);
    }
} 
console.log(`int i, w = G.mapWidth, m = G.me.y * w + G.me.x; if (${parts.join(' || ')});`);