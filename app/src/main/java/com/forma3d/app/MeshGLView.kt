package com.forma3d.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

class MeshGLView(context: Context) : GLSurfaceView(context) {
    private val r = MeshRenderer()
    private var px = 0f
    private var py = 0f
    private var zoom = 1f
    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            zoom = (zoom * d.scaleFactor).coerceIn(0.25f, 8f); r.zoom = zoom; return true
        }
    })
    init { setEGLContextClientVersion(2); setRenderer(r); renderMode = RENDERMODE_CONTINUOUSLY }
    fun setMesh(mesh: MeshData) { queueEvent { r.setMesh(mesh) } }
    fun resetCamera() { zoom=1f; r.zoom=1f; r.rx=18f; r.ry=-25f }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        pinch.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { px=e.x; py=e.y }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !pinch.isInProgress) {
                r.ry += (e.x-px)*0.55f
                r.rx = (r.rx+(e.y-py)*0.45f).coerceIn(-89f,89f)
                px=e.x; py=e.y
            }
        }
        return true
    }
}

private class MeshRenderer : GLSurfaceView.Renderer {
    @Volatile var rx=18f
    @Volatile var ry=-25f
    @Volatile var zoom=1f
    private var program=0
    private var buffer: FloatBuffer?=null
    private var count=0
    private val proj=FloatArray(16); private val view=FloatArray(16)
    private val model=FloatArray(16); private val mv=FloatArray(16); private val mvp=FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.067f,0.082f,0.114f,1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vs=shader(GLES20.GL_VERTEX_SHADER, "attribute vec3 p; attribute vec3 n; uniform mat4 mvp; varying float l; void main(){ l=0.35+0.65*max(dot(normalize(n),normalize(vec3(0.4,0.8,1.0))),0.0); gl_Position=mvp*vec4(p,1.0); }")
        val fs=shader(GLES20.GL_FRAGMENT_SHADER, "precision mediump float; varying float l; void main(){ gl_FragColor=vec4(vec3(0.20,0.48,0.92)*l,1.0); }")
        program=GLES20.glCreateProgram()
        GLES20.glAttachShader(program,vs); GLES20.glAttachShader(program,fs)
        GLES20.glBindAttribLocation(program,0,"p"); GLES20.glBindAttribLocation(program,1,"n")
        GLES20.glLinkProgram(program)
    }

    fun setMesh(mesh: MeshData) {
        val d=mesh.vertices
        if (d.isEmpty()) return
        var ax=Float.POSITIVE_INFINITY; var ay=ax; var az=ax
        var bx=Float.NEGATIVE_INFINITY; var by=bx; var bz=bx
        for (i in d.indices step 6) {
            ax=min(ax,d[i]); ay=min(ay,d[i+1]); az=min(az,d[i+2])
            bx=max(bx,d[i]); by=max(by,d[i+1]); bz=max(bz,d[i+2])
        }
        val cx=(ax+bx)/2f; val cy=(ay+by)/2f; val cz=(az+bz)/2f
        val s=2.2f/max(max(bx-ax,max(by-ay,bz-az)),1e-5f)
        val norm=d.copyOf()
        for (i in norm.indices step 6) {
            norm[i]=(norm[i]-cx)*s; norm[i+1]=(norm[i+1]-cy)*s; norm[i+2]=(norm[i+2]-cz)*s
        }
        buffer=ByteBuffer.allocateDirect(norm.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(norm); position(0) }
        count=norm.size/6
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0,0,w,h)
        Matrix.perspectiveM(proj,0,45f,w.toFloat()/h.coerceAtLeast(1),0.1f,100f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (count==0 || program==0) return
        Matrix.setLookAtM(view,0,0f,0f,5.5f/zoom,0f,0f,0f,0f,1f,0f)
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,rx,1f,0f,0f); Matrix.rotateM(model,0,ry,0f,1f,0f)
        Matrix.multiplyMM(mv,0,view,0,model,0); Matrix.multiplyMM(mvp,0,proj,0,mv,0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program,"mvp"),1,false,mvp,0)
        val b=buffer ?: return
        b.position(0); GLES20.glEnableVertexAttribArray(0); GLES20.glEnableVertexAttribArray(1)
        GLES20.glVertexAttribPointer(0,3,GLES20.GL_FLOAT,false,24,b)
        b.position(3); GLES20.glVertexAttribPointer(1,3,GLES20.GL_FLOAT,false,24,b)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count)
        GLES20.glDisableVertexAttribArray(0); GLES20.glDisableVertexAttribArray(1)
    }

    private fun shader(type:Int, source:String):Int {
        val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,source); GLES20.glCompileShader(s); return s
    }
}
