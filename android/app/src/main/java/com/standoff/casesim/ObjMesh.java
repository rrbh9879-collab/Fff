package com.standoff.casesim;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Upgraded Wavefront .obj loader returning interleaved OpenGL ES 2.0 vertex buffers:
 * position(3) + normal(3) + uv(2) = 8 floats (32 bytes) per vertex.
 * Computes smooth fallback face normals if missing and supports normalized weapon viewmodels
 * as well as real-scale world geometry.
 */
public final class ObjMesh {
    public final FloatBuffer buffer;
    public final int vertexCount;
    public final float radius;

    private ObjMesh(FloatBuffer buffer, int vertexCount, float radius) {
        this.buffer = buffer;
        this.vertexCount = vertexCount;
        this.radius = radius;
    }

    public static ObjMesh loadFromFile(File file) {
        return loadInternal(file, true, 2.8f);
    }

    public static ObjMesh loadScaled(File file, float targetSpan) {
        return loadInternal(file, true, targetSpan);
    }

    public static ObjMesh loadWorldMesh(File file) {
        return loadInternal(file, false, 1.0f);
    }

    private static ObjMesh loadInternal(File file, boolean normalize, float targetSpan) {
        if (file == null || !file.isFile() || file.length() < 16) return null;
        List<float[]> pos = new ArrayList<>(2048);
        List<float[]> uv = new ArrayList<>(2048);
        List<float[]> norm = new ArrayList<>(2048);
        List<Float> out = new ArrayList<>(12288);

        float minX = 1e9f, minY = 1e9f, minZ = 1e9f;
        float maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(new BufferedInputStream(new FileInputStream(file), 65536)))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) continue;
                char c0 = line.charAt(0);
                if (c0 == '#') continue;
                if (c0 == 'v') {
                    String[] p = line.trim().split("\\s+");
                    if (p[0].equals("v") && p.length >= 4) {
                        float x = Float.parseFloat(p[1]);
                        float y = Float.parseFloat(p[2]);
                        float z = Float.parseFloat(p[3]);
                        pos.add(new float[]{x, y, z});
                        if (x < minX) minX = x; if (x > maxX) maxX = x;
                        if (y < minY) minY = y; if (y > maxY) maxY = y;
                        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
                    } else if (p[0].equals("vt") && p.length >= 3) {
                        uv.add(new float[]{Float.parseFloat(p[1]), 1.0f - Float.parseFloat(p[2])});
                    } else if (p[0].equals("vn") && p.length >= 4) {
                        norm.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                    }
                } else if (c0 == 'f') {
                    String[] p = line.trim().split("\\s+");
                    if (p.length >= 4) {
                        for (int i = 1; i + 2 < p.length; i++) {
                            appendTri(out, p[1], p[i + 1], p[i + 2], pos, uv, norm);
                        }
                    }
                }
            }
        } catch (Throwable e) {
            return null;
        }

        int vCount = out.size() / 8;
        if (vCount <= 0) return null;

        float cx = normalize ? (minX + maxX) * 0.5f : 0f;
        float cy = normalize ? (minY + maxY) * 0.5f : 0f;
        float cz = normalize ? (minZ + maxZ) * 0.5f : 0f;
        float span = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        float scale = (normalize && span > 1e-4f) ? (targetSpan / span) : 1f;

        ByteBuffer bb = ByteBuffer.allocateDirect(out.size() * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        for (int i = 0; i < out.size(); i += 8) {
            fb.put((out.get(i) - cx) * scale);
            fb.put((out.get(i + 1) - cy) * scale);
            fb.put((out.get(i + 2) - cz) * scale);
            fb.put(out.get(i + 3));
            fb.put(out.get(i + 4));
            fb.put(out.get(i + 5));
            fb.put(out.get(i + 6));
            fb.put(out.get(i + 7));
        }
        fb.position(0);
        return new ObjMesh(fb, vCount, span * 0.5f * scale);
    }

    private static int resolveIndex(String s, int size) {
        if (s == null || s.isEmpty()) return -1;
        int idx = Integer.parseInt(s);
        return idx < 0 ? size + idx : idx - 1;
    }

    private static void appendTri(List<Float> out, String a, String b, String c,
                                  List<float[]> pos, List<float[]> uv, List<float[]> norm) {
        int[] ia = parseTok(a, pos.size(), uv.size(), norm.size());
        int[] ib = parseTok(b, pos.size(), uv.size(), norm.size());
        int[] ic = parseTok(c, pos.size(), uv.size(), norm.size());
        float[] va = getOr(pos, ia[0], 0, 0, 0);
        float[] vb = getOr(pos, ib[0], 0, 0, 0);
        float[] vc = getOr(pos, ic[0], 0, 0, 0);

        float fnx = 0, fny = 1, fnz = 0;
        if (ia[2] < 0 || ib[2] < 0 || ic[2] < 0) {
            float ux = vb[0] - va[0], uy = vb[1] - va[1], uz = vb[2] - va[2];
            float wx = vc[0] - va[0], wy = vc[1] - va[1], wz = vc[2] - va[2];
            fnx = uy * wz - uz * wy;
            fny = uz * wx - ux * wz;
            fnz = ux * wy - uy * wx;
            float len = (float) Math.sqrt(fnx * fnx + fny * fny + fnz * fnz);
            if (len > 1e-6f) { fnx /= len; fny /= len; fnz /= len; }
            else { fnx = 0; fny = 1; fnz = 0; }
        }

        putVert(out, va, ia[2] >= 0 ? getOr(norm, ia[2], 0, 1, 0) : new float[]{fnx, fny, fnz}, getOr2(uv, ia[1], va[0] * 0.2f, va[2] * 0.2f));
        putVert(out, vb, ib[2] >= 0 ? getOr(norm, ib[2], 0, 1, 0) : new float[]{fnx, fny, fnz}, getOr2(uv, ib[1], vb[0] * 0.2f, vb[2] * 0.2f));
        putVert(out, vc, ic[2] >= 0 ? getOr(norm, ic[2], 0, 1, 0) : new float[]{fnx, fny, fnz}, getOr2(uv, ic[1], vc[0] * 0.2f, vc[2] * 0.2f));
    }

    private static int[] parseTok(String tok, int ps, int ts, int ns) {
        String[] parts = tok.split("/");
        int vi = resolveIndex(parts[0], ps);
        int ti = parts.length > 1 ? resolveIndex(parts[1], ts) : -1;
        int ni = parts.length > 2 ? resolveIndex(parts[2], ns) : -1;
        return new int[]{vi, ti, ni};
    }

    private static float[] getOr(List<float[]> list, int idx, float dx, float dy, float dz) {
        return (idx >= 0 && idx < list.size()) ? list.get(idx) : new float[]{dx, dy, dz};
    }

    private static float[] getOr2(List<float[]> list, int idx, float du, float dv) {
        return (idx >= 0 && idx < list.size()) ? list.get(idx) : new float[]{du, dv};
    }

    private static void putVert(List<Float> out, float[] v, float[] n, float[] t) {
        out.add(v[0]); out.add(v[1]); out.add(v[2]);
        out.add(n[0]); out.add(n[1]); out.add(n[2]);
        out.add(t[0]); out.add(t[1]);
    }
}
