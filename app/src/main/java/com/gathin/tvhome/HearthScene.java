package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.os.SystemClock;
import android.widget.FrameLayout;
import android.util.Log;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES20.*;

/** Offline Christmas room. The original 24-second shader loop has no clock, weather or audio. */
final class HearthScene extends FrameLayout {
    private GLSurfaceView surface;
    private boolean running;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running || surface == null) return;
            surface.requestRender();
            postDelayed(this, 33);
        }
    };

    HearthScene(Context context) {
        super(context);
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        if (manager == null || manager.getDeviceConfigurationInfo().reqGlEsVersion < 0x20000) {
            showStill();
            return;
        }
        surface = new GLSurfaceView(context);
        surface.setEGLContextClientVersion(2);
        surface.setRenderer(new Scene(getResources(), () -> post(this::showStill)));
        surface.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        addView(surface, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    }

    private void showStill() {
        stop();
        if (surface != null) {
            removeView(surface);
            surface = null;
        }
        ImageView still = new ImageView(getContext());
        still.setScaleType(ImageView.ScaleType.CENTER_CROP);
        still.setImageResource(R.drawable.saver_hearth);
        addView(still, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    }

    void start() {
        if (surface == null || running) return;
        running = true;
        surface.onResume();
        tick.run();
    }

    void stop() {
        if (!running) return;
        running = false;
        removeCallbacks(tick);
        surface.onPause();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private static final class Scene implements GLSurfaceView.Renderer {
        final Resources resources;
        final Runnable fallback;
        Layer room, lights;
        final long start = SystemClock.elapsedRealtime();
        float aspect, scale;
        Scene(Resources resources, Runnable fallback) {
            this.resources = resources;
            this.fallback = fallback;
        }
        String text(String name) throws IOException {
            try (InputStream in = resources.getAssets().open("hearth/" + name)) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) bytes.write(buf, 0, n);
                return bytes.toString("UTF-8");
            }
        }
        int shader(String path, int type) throws IOException {
            int id = glCreateShader(type);
            glShaderSource(id, text(path));
            glCompileShader(id);
            int[] status = new int[1];
            glGetShaderiv(id, GL_COMPILE_STATUS, status, 0);
            if (status[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(id));
            return id;
        }
        final class Layer {
            final int id, time, crop, size, fields;
            final FloatBuffer data;
            Layer(String name, int fields, float[] points) throws IOException {
                this.fields = fields;
                data = ByteBuffer.allocateDirect(points.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
                data.put(points).rewind();
                id = glCreateProgram();
                int vs = shader(name + ".vert", GL_VERTEX_SHADER);
                int fs = shader(name + ".frag", GL_FRAGMENT_SHADER);
                glAttachShader(id, vs);
                glAttachShader(id, fs);
                glBindAttribLocation(id, 0, "pos");
                glLinkProgram(id);
                glDeleteShader(vs);
                glDeleteShader(fs);
                int[] status = new int[1];
                glGetProgramiv(id, GL_LINK_STATUS, status, 0);
                if (status[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(id));
                time = glGetUniformLocation(id, "time");
                crop = glGetUniformLocation(id, "crop");
                size = glGetUniformLocation(id, "scale");
            }
            void draw(float t) {
                glUseProgram(id);
                glVertexAttribPointer(0, fields, GL_FLOAT, false, 0, data);
                glUniform2f(crop, Math.min(1, aspect), Math.min(1, 1/aspect));
                glUniform1f(time, t);
                glUniform1f(size, scale);
                glDrawArrays(fields == 2 ? GL_TRIANGLE_STRIP : GL_POINTS, 0, data.capacity()/fields);
            }
        }
        @Override public void onSurfaceCreated(GL10 unused, EGLConfig config) {
            try {
                room = new Layer("room", 2, new float[]{-1,-1,1,-1,-1,1,1,1});
                String[] tokens = text("lights.txt").trim().split("\\s+");
                float[] points = new float[tokens.length];
                for (int i=0; i<points.length; i++) points[i] = Float.parseFloat(tokens[i]);
                lights = new Layer("lights", 4, points);
                glEnableVertexAttribArray(0);
                int[] tex = new int[1];
                glGenTextures(1, tex, 0);
                glBindTexture(GL_TEXTURE_2D, tex[0]);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
                Bitmap image = BitmapFactory.decodeResource(resources, R.drawable.saver_hearth);
                GLUtils.texImage2D(GL_TEXTURE_2D, 0, image, 0);
                image.recycle();
                glBlendFunc(GL_ONE, GL_ONE);
                if (glGetError() != GL_NO_ERROR) throw new IllegalStateException("Texture upload failed");
            } catch (IOException | RuntimeException e) {
                Log.e("Hearth", "Unable to initialize the scene", e);
                room = null;
                fallback.run();
            }
        }
        @Override public void onSurfaceChanged(GL10 unused, int w, int h) {
            glViewport(0,0,w,h);
            aspect = w*768f/(h*1376f);
            scale = Math.max(w/1376f,h/768f);
        }
        @Override public void onDrawFrame(GL10 unused) {
            if (room == null) return;
            float t = ((SystemClock.elapsedRealtime()-start)%24000L)/24000f;
            glDisable(GL_BLEND);
            room.draw(t);
            glEnable(GL_BLEND);
            lights.draw(t);
        }
    }
}
