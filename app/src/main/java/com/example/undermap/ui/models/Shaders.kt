package com.example.undermap.ui.models

const val POINTS_MAX = 256

const val GRADIENT_BORDER_SHADER = """
uniform float2 points[$POINTS_MAX];
uniform int pointCount;
uniform float halfWidth;
uniform float4 colorInner;
uniform float4 colorOuter;
uniform float aa;

float distToOpenPolyline(float2 p) {
    float d = 1e9;
    for (int i = 0; i < $POINTS_MAX - 1; i++) {
        if (i >= pointCount - 1) break;
        float2 a = points[i];
        float2 b = points[i + 1];
        float2 pa = p - a;
        float2 ba = b - a;
        float t = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
        float2 proj = a + ba * t;
        d = min(d, distance(p, proj));
    }
    return d;
}

bool insideClosedPolygon(float2 p) {
    bool inside = false;
    for (int i = 0; i < $POINTS_MAX; i++) {
        if (i >= pointCount) break;

        float2 vi = points[i];
        float2 vj = (i == pointCount - 1) ? points[0] : points[i + 1];

        bool c1 = vi.y > p.y;
        bool c2 = vj.y > p.y;
        if (c1 != c2) {
            float slope = (vj.x - vi.x) / (vj.y - vi.y);
            float xIntersect = vi.x + (p.y - vi.y) * slope;
            if (p.x < xIntersect) {
                inside = !inside;
            }
        }
    }
    return inside;
}

half4 main(float2 fragCoord) {
    // 1. Измеряем расстояние от пикселя до самой линии
    float distOpen = distToOpenPolyline(fragCoord);

    bool inside = insideClosedPolygon(fragCoord);

    // 3. Нормализуем t от 0.0 (внутри) до 1.0 (снаружи) вдоль всей ширины обводки
    float signedDist = inside ? -distOpen : distOpen;
    float t = clamp((signedDist + halfWidth) / (2.0 * halfWidth), 0.0, 1.0);
    float4 col = mix(colorInner, colorOuter, t);

    float edgeDist = distOpen - halfWidth;
    float alpha = 1.0 - smoothstep(-aa, aa, edgeDist);
    col.a *= alpha;

    return half4(col.r * col.a, col.g * col.a, col.b * col.a, col.a);
}
"""