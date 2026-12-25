uniform mat4 uMVP;
uniform mat4 uModel;
attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec2 aTex;
varying vec3 vNormal;
varying vec2 vTex;
varying float vDist;

void main() {
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    vNormal = normalize(mat3(uModel) * aNormal);
    vTex = aTex;
    vec4 viewPos = uMVP * vec4(aPos, 1.0);
    vDist = length(viewPos.xyz);
    gl_Position = viewPos;
}
