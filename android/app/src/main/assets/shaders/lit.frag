precision mediump float;
uniform vec3 uColor;
uniform vec3 uLightDir;
uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;
uniform float uUseTex;
uniform sampler2D uTex;
varying vec3 vNormal;
varying vec2 vTex;
varying float vDist;

void main() {
    vec3 n = normalize(vNormal);
    float diff = max(dot(n, normalize(uLightDir)), 0.0);
    float ambient = 0.42;
    vec3 baseCol = uUseTex > 0.5 ? texture2D(uTex, vTex).rgb * uColor : uColor;
    vec3 lit = baseCol * (ambient + diff * 0.72);
    float fog = clamp((vDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
    vec3 finalCol = mix(lit, uFogColor, fog);
    gl_FragColor = vec4(finalCol, 1.0);
}
