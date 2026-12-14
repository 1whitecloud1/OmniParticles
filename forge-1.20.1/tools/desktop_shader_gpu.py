"""Plain Windows OpenGL offscreen backend for the same-camera audit.
Test tooling only: no Minecraft/process settings or user data are touched.
"""
import base64
import ctypes as C
import io
import re
from pathlib import Path
import zipfile

import numpy as np
from PIL import Image

U,I,F,S,P,CStr,B=C.c_uint,C.c_int,C.c_float,C.c_ssize_t,C.c_void_p,C.c_char_p,C.c_ubyte
G = {
    "GetString":(CStr,U),"GenVertexArrays":(None,I,P),"BindVertexArray":(None,U),
    "GenBuffers":(None,I,P),"BindBuffer":(None,U,U),"BufferData":(None,U,S,P,U),
    "DeleteBuffers":(None,I,P),"VertexAttribPointer":(None,U,I,U,B,I,P),
    "EnableVertexAttribArray":(None,U),"CreateShader":(U,U),"ShaderSource":(None,U,I,P,P),
    "CompileShader":(None,U),"GetShaderiv":(None,U,U,P),"GetShaderInfoLog":(None,U,I,P,P),
    "DeleteShader":(None,U),"CreateProgram":(U,),"AttachShader":(None,U,U),
    "BindAttribLocation":(None,U,U,CStr),"TransformFeedbackVaryings":(None,U,I,P,U),
    "LinkProgram":(None,U),"GetProgramiv":(None,U,U,P),"GetProgramInfoLog":(None,U,I,P,P),
    "UseProgram":(None,U),"GetUniformLocation":(I,U,CStr),"Uniform1i":(None,I,I),
    "Uniform1f":(None,I,F),"Uniform2fv":(None,I,I,P),"Uniform3fv":(None,I,I,P),
    "Uniform4fv":(None,I,I,P),"UniformMatrix4fv":(None,I,I,B,P),"GenTextures":(None,I,P),
    "BindTexture":(None,U,U),"TexImage2D":(None,U,I,I,I,I,I,U,U,P),"TexParameteri":(None,U,U,I),
    "ActiveTexture":(None,U),"Enable":(None,U),"Disable":(None,U),"DepthFunc":(None,U),
    "BlendFunc":(None,U,U),"DepthMask":(None,B),"ClearColor":(None,F,F,F,F),"Clear":(None,U),
    "DrawArrays":(None,U,I,I),"GenFramebuffers":(None,I,P),"BindFramebuffer":(None,U,U),
    "FramebufferTexture2D":(None,U,U,U,U,I),"GenRenderbuffers":(None,I,P),
    "BindRenderbuffer":(None,U,U),"RenderbufferStorage":(None,U,U,I,I),
    "FramebufferRenderbuffer":(None,U,U,U,U),"CheckFramebufferStatus":(U,U),
    "Viewport":(None,I,I,I,I),"ReadPixels":(None,I,I,I,I,U,U,P),"GetError":(U,),
    "BindBufferBase":(None,U,U,U),"BeginTransformFeedback":(None,U),"EndTransformFeedback":(None,),
    "GetBufferSubData":(None,U,S,S,P),"DeleteFramebuffers":(None,I,P),
    "DeleteRenderbuffers":(None,I,P),"DeleteTextures":(None,I,P),
}

A_BUFFER, TF_BUFFER, TEX, FRAME, RENDER = 0x8892,0x8C8E,0x0DE1,0x8D40,0x8D41


def portable_desktop(source):
    # Source shaders arrived through the ESSL audit stage; preserve every
    # equation and define, removing only ESSL-version and precision grammar.
    return re.sub(r"\b(?:lowp|mediump|highp)\b","", re.sub(r"(?m)^precision \w+ \w+;\s*$","",
                  source.replace("#version 300 es","#version 330 core",1)))


def dll(path, generated):
    if path.suffix.lower()==".dll":
        return path
    with zipfile.ZipFile(path) as source:
        match=[n for n in source.namelist() if n.rsplit("/",1)[-1].lower()=="glfw.dll"]
        if len(match)!=1: raise ValueError("exactly one Windows x64 GLFW native required")
        image=source.read(match[0])
    generated.mkdir(exist_ok=True, parents=True)
    out=generated/"glfw.dll"
    if not out.exists() or out.read_bytes()!=image: out.write_bytes(image)
    return out.resolve()


class DesktopGpu:
    def __init__(self,native,generated):
        self.path=dll(native,generated)
        self.programs={}; self.meshes={}; self.textures={}; self.gl={}
        self.window=None

    def __enter__(self):
        self.glfw=C.CDLL(str(self.path))
        self.glfw.glfwCreateWindow.argtypes=[I,I,CStr,P,P]; self.glfw.glfwCreateWindow.restype=P
        self.glfw.glfwMakeContextCurrent.argtypes=[P]; self.glfw.glfwDestroyWindow.argtypes=[P]
        self.glfw.glfwGetProcAddress.argtypes=[CStr]; self.glfw.glfwGetProcAddress.restype=P
        self.glfw.glfwWindowHint.argtypes=[I,I]
        if not self.glfw.glfwInit(): raise RuntimeError("GLFW initialization failed")
        self.glfw.glfwWindowHint(0x00020004,0) # GLFW_VISIBLE
        self.glfw.glfwWindowHint(0x00022002,3) # version major
        self.glfw.glfwWindowHint(0x00022003,3) # version minor
        self.glfw.glfwWindowHint(0x00022008,0x00032001) # core profile
        self.window=self.glfw.glfwCreateWindow(16,16,b"OmniParticles paired shader QA",None,None)
        if not self.window:
            self.glfw.glfwTerminate()
            raise RuntimeError("cannot create hidden GL 3.3 context")
        self.glfw.glfwMakeContextCurrent(self.window)
        for name,(restype,*parameters) in G.items():
            ptr=self.glfw.glfwGetProcAddress(("gl"+name).encode())
            if not ptr: raise RuntimeError("desktop GL lacks "+name)
            self.gl[name]=C.WINFUNCTYPE(restype,*parameters)(ptr)
        return self

    def __exit__(self,*ignored):
        if self.window: self.glfw.glfwDestroyWindow(self.window)
        self.glfw.glfwTerminate()

    def call(self,fn,*args):
        return getattr(self,fn)(*args)

    def hardware(self):
        return self.gl["GetString"](0x1F01).decode("ascii","replace")

    def identifier(self,kind):
        number=U()
        self.gl["Gen"+kind](1,C.byref(number))
        return number

    def inspect(self,kind,item,flag):
        status=I(); g=self.gl
        g["Get"+kind+"iv"](item,flag,C.byref(status))
        if status.value: return ""
        size=I()
        g["Get"+kind+"iv"](item,0x8B84,C.byref(size))
        response=C.create_string_buffer(max(1,size.value))
        g["Get"+kind+"InfoLog"](item,len(response),None,response)
        return response.value.decode("utf-8","replace") or "no driver diagnostic"

    def linked(self,name,vs,fs,uv,fields):
        g=self.gl; program=g["CreateProgram"](); staged=[]
        for kind,source in ((0x8B31,vs),(0x8B30,fs)):
            shader=g["CreateShader"](kind); staged.append(shader)
            encoded=CStr(portable_desktop(source).encode())
            g["ShaderSource"](shader,1,C.byref(encoded),None);g["CompileShader"](shader)
            if error:=self.inspect("Shader",shader,0x8B81):return f"shader {kind:x}: {error}"
            g["AttachShader"](program,shader)
        g["BindAttribLocation"](program,0,uv.encode())
        if fields:
            names=(CStr*len(fields))(*(x.encode() for x in fields))
            g["TransformFeedbackVaryings"](program,len(fields),names,0x8C8C)
        g["LinkProgram"](program)
        if error:=self.inspect("Program",program,0x8B82):return error
        for shader in staged:g["DeleteShader"](shader)
        self.programs[name]=program
        return ""

    def mesh(self,version,name,encoding):
        g=self.gl; arr=self.identifier("VertexArrays"); g["BindVertexArray"](arr.value)
        buf=self.identifier("Buffers"); g["BindBuffer"](A_BUFFER,buf.value)
        values=np.frombuffer(base64.b64decode(encoding),"<f4")
        g["BufferData"](A_BUFFER,values.nbytes,values.ctypes.data,0x88E4)
        g["VertexAttribPointer"](0,2,0x1406,0,0,None);g["EnableVertexAttribArray"](0)
        self.meshes[name]=(arr.value,values.size//2)

    def texture(self,version,name,w,h,encoded):
        g=self.gl; image=self.identifier("Textures"); g["BindTexture"](TEX,image.value)
        pixels=np.frombuffer(base64.b64decode(encoded),np.uint8)
        g["TexImage2D"](TEX,0,0x8058,w,h,0,0x1908,0x1401,pixels.ctypes.data)
        for code in (0x2800,0x2801):g["TexParameteri"](TEX,code,0x2600)
        for code in (0x2802,0x2803):g["TexParameteri"](TEX,code,0x812F)
        self.textures[name]=image.value

    def bind(self,draw):
        g=self.gl; program=self.programs[draw["program"]];mesh,count=self.meshes[draw["mesh"]]
        g["UseProgram"](program);g["BindVertexArray"](mesh)
        for unit,name in enumerate(draw["textures"]):
            g["ActiveTexture"](0x84C0+unit);g["BindTexture"](TEX,self.textures[name])
        for key,row in draw["uniforms"].items():
            location=g["GetUniformLocation"](program,key.encode())
            if location<0:continue
            if key.startswith(("TEXTURE_","Sampler")):g["Uniform1i"](location,int(row[0]))
            elif len(row)==1:g["Uniform1f"](location,row[0])
            elif len(row)==16:g["UniformMatrix4fv"](location,1,0,(F*16)(*row))
            else:g[f"Uniform{len(row)}fv"](location,1,(F*len(row))(*row))
        return count

    def render(self,version,size,clear,draws):
        g=self.gl;w,h=size
        frame=self.identifier("Framebuffers");g["BindFramebuffer"](FRAME,frame.value)
        color=self.identifier("Textures");g["BindTexture"](TEX,color.value)
        g["TexImage2D"](TEX,0,0x8058,w,h,0,0x1908,0x1401,None)
        g["FramebufferTexture2D"](FRAME,0x8CE0,TEX,color.value,0)
        depth=self.identifier("Renderbuffers");g["BindRenderbuffer"](RENDER,depth.value)
        g["RenderbufferStorage"](RENDER,0x81A6,w,h)
        g["FramebufferRenderbuffer"](FRAME,0x8D00,RENDER,depth.value)
        if g["CheckFramebufferStatus"](FRAME)!=0x8CD5:raise RuntimeError("incomplete audit framebuffer")
        g["Viewport"](0,0,w,h);g["ClearColor"](*clear,1);g["Clear"](0x4100)
        g["Enable"](0x0BE2);g["BlendFunc"](0x0302,0x0303);g["DepthFunc"](0x0203)
        for draw in draws:
            (g["Disable"] if draw["overlay"] else g["Enable"])(0x0B71)
            g["DepthMask"](0 if draw["overlay"] else 1)
            g["DrawArrays"](4,0,self.bind(draw))
        data=np.empty((h,w,4),np.uint8);g["ReadPixels"](0,0,w,h,0x1908,0x1401,data.ctypes.data)
        g["DepthMask"](1);g["BindFramebuffer"](FRAME,0)
        g["DeleteFramebuffers"](1,C.byref(frame));g["DeleteRenderbuffers"](1,C.byref(depth))
        g["DeleteTextures"](1,C.byref(color))
        if err:=g["GetError"](): raise RuntimeError(f"desktop render GL error {err:#x}")
        f=io.BytesIO()
        Image.fromarray(data[::-1],"RGBA").save(f,format="PNG")
        return base64.b64encode(f.getvalue()).decode()

    def signatures(self,draw,width):
        g=self.gl;count=self.bind(draw);buf=self.identifier("Buffers")
        result=np.empty((count,width),"<f4")
        g["BindBuffer"](TF_BUFFER,buf.value);g["BufferData"](TF_BUFFER,result.nbytes,None,0x88E1)
        g["BindBufferBase"](TF_BUFFER,0,buf.value)
        g["Enable"](0x8C89);g["BeginTransformFeedback"](0);g["DrawArrays"](0,0,count)
        g["EndTransformFeedback"]();g["Disable"](0x8C89)
        g["GetBufferSubData"](TF_BUFFER,0,result.nbytes,result.ctypes.data)
        g["BindBufferBase"](TF_BUFFER,0,0);g["DeleteBuffers"](1,C.byref(buf))
        if err:=g["GetError"]():raise RuntimeError(f"desktop transform feedback GL error {err:#x}")
        return base64.b64encode(result.tobytes()).decode()
