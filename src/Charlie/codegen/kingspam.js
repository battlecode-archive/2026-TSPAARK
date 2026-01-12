const locations = [
    [-2, 3],
    [-1, 3],
    [0, 3],
    [1, 3],
    [2, 3],
    [3, -2],
    [3, -1],
    [3, 0],
    [3, 1],
    [3, 2],
    [-2, -3],
    [-1, -3],
    [0, -3],
    [1, -3],
    [2, -3],
    [-3, -2],
    [-3, -1],
    [-3, 0],
    [-3, 1],
    [-3, 2],
];
const parts = [];
function append(...coords) {
    const [x, y] = coords; // peak
    // m + y * w + x (translated location)
    // G.rc.onTheMap(G.me.translate(x, y)) (on the map)
    // since we're only searching visible locations we shouldn't have to worry about null
    // if it is null then something is fucked
    // G.mapData[].isWall() (wall thing)
    // remove all relevant locations
    const sections = [`(!G.rc.onTheMap(G.me.translate(${x}, ${y})) || G.mapData[m${y != 0 ? ` + ${y} * w` : ''}${x != 0 ? ` + ${x}` : ''}].isWall())`];
    for (const [dx, dy] of locations) {
        // offset locs by 3 to avoid negative map positions (MapLocationSet borks)
        if (Math.max(Math.abs(dx - x), Math.abs(dy - y)) <= 1) sections.push(`locs.remove(${dx + 3}, ${dy + 3})`);
    }
    sections.push('false');
    if (sections.length > 2)
        parts.push(`(${sections.join(' && ')})`);
}
for (let dy = -4; dy <= -2; dy++) {
    for (let dx = -3; dx <= 3; dx++) {
        append(dx, dy);
    }
}
for (let dy = 2; dy <= 4; dy++) {
    for (let dx = -3; dx <= 3; dx++) {
        append(dx, dy);
    }
}
for (let dy = -1; dy <= 1; dy++) {
    for (let dx = -4; dx <= -2; dx++) {
        append(dx, dy);
    }
}
for (let dy = -1; dy <= 1; dy++) {
    for (let dx = 2; dx <= 4; dx++) {
        append(dx, dy);
    }
}
append(-4, -3);
append(-4, -2);
append(4, -3);
append(4, -2);
append(-4, 3);
append(-4, 2);
append(4, 3);
append(4, 2);
console.log(`int w = G.mapWidth, m = G.me.y * w + G.me.x; if (${parts.join(' || ')});`);