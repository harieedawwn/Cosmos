import bpy, math, sys, numpy as np
from mathutils import Vector
out,w,h,S=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),int(sys.argv[4])
ang,off=float(sys.argv[5]),float(sys.argv[6])      # fold line: normal angle (deg), distance from the centre
faceC,backC=sys.argv[7],sys.argv[8]
asp=h/w
HEM=float(sys.argv[9])
bpy.ops.wm.read_factory_settings(use_empty=True); sc=bpy.context.scene
NX,NZ=520,760
X,Z=np.meshgrid(np.linspace(-1.1,1.1,NX),np.linspace(HEM,1.15*asp,NZ))
def folds(X,Z,px,pz,seed,amp):
    r=np.random.default_rng(seed); dx,dz=X-px,Z-pz; R=np.hypot(dx,dz); T=np.arctan2(dz,dx)
    T=T+.10*np.sin(1.7*R+r.random()*6)+.035*np.sin(4.1*R+r.random()*6+3*T)
    y=0
    for f,a in((5.5,1),(9.3,.75),(15.7,.42),(27,.13)):
        m=.35+.65*np.sin(1.3*R+r.random()*6+f*T*.23)**2
        s=np.sin(f*T+r.random()*6+.55*np.sin(f*.5*T+r.random()*6))
        y=y+a*m*(1-2*np.abs(s)**1.5)/f*2.2
    return y*amp*np.clip(R,0,1.9)**.85
nx,nz=math.cos(math.radians(ang)),math.sin(math.radians(ang)); 
# a soft bend of the fold line itself, so it is cloth and not paper
t=-X*nz+Z*nx; d=X*nx+Z*nz-off+.05*np.sin(1.9*t+.6)+.018*np.sin(5.3*t+1)
rr=.085+.03*np.sin(2.1*t+2)
Y=folds(X,Z,-1.35,1.5*asp,4,.16)
Y2=folds(X,Z,1.5,-1.3*asp,11,.17)
dd=np.clip(d,0,None); th=np.minimum(dd/rr,math.pi); over=np.clip(dd-math.pi*rr,0,None)
shift=np.where(d>0, rr*np.sin(th)-over-dd, 0)
near=np.exp(-(d/.16)**2)
Xn=X+nx*shift; Zn=Z+nz*shift
lift=np.where(d>0, rr*(1-np.cos(th)),0)
k=np.clip(over/.6,0,1); k=k*k*(3-2*k)
Yn=-(Y*(1-near*.55)*np.where(d>0,1-np.clip(dd/(math.pi*rr),0,1),1)+lift+ k*(Y2*.8)+ .03*k)
Xn=Xn; Zn=Zn+.022*np.sin(3.1*X+1)*np.exp(-((Z-HEM)/.25)**2)*np.clip(-d/.3,0,1)
Yn=Yn-Yn.max()
co=np.stack([Xn,Yn,Zn],-1).reshape(-1,3)
idx=np.arange(NX*NZ).reshape(NZ,NX); F=np.stack([idx[:-1,:-1],idx[:-1,1:],idx[1:,1:],idx[1:,:-1]],-1).reshape(-1,4)
me=bpy.data.meshes.new('s'); me.from_pydata(co.tolist(),[],F.tolist()); me.polygons.foreach_set('use_smooth',[True]*len(me.polygons))
uv=me.uv_layers.new(name='u'); li=np.empty(len(me.loops),int); me.loops.foreach_get('vertex_index',li); uv.data.foreach_set('uv',np.stack([(li%NX)/NX*1.0,(li//NX)/NX],-1).ravel())
o=bpy.data.objects.new('s',me); sc.collection.objects.link(o); o.modifiers.new('sm','SMOOTH').iterations=2
so=o.modifiers.new('t','SOLIDIFY'); so.thickness=.004; so.offset=0; so.use_rim=True
def lin(h): 
    r=[int(h[i:i+2],16)/255 for i in (0,2,4)]; return [(c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4) for c in r]+[1]
mt=bpy.data.materials.new('m'); mt.use_nodes=True; nt=mt.node_tree; b=nt.nodes['Principled BSDF']; L=nt.links
at=nt.nodes.new('ShaderNodeAttribute'); at.attribute_name='side'
mx=nt.nodes.new('ShaderNodeMix'); mx.data_type='RGBA'; L.new(at.outputs['Fac'],mx.inputs[0]); mx.inputs[6].default_value=lin(faceC); mx.inputs[7].default_value=lin(backC); L.new(mx.outputs[2],b.inputs['Base Color'])
side=me.attributes.new('side','FLOAT','POINT'); side.data.foreach_set('value',np.clip((th.ravel()-1.35)/.25,0,1).astype(np.float32))
b.inputs['Roughness'].default_value=.34; b.inputs['Metallic'].default_value=.22; b.inputs['Anisotropic'].default_value=.6; b.inputs['Sheen Weight'].default_value=.4; b.inputs['Sheen Roughness'].default_value=.3; L.new(mx.outputs[2],b.inputs['Sheen Tint'])
wv=nt.nodes.new('ShaderNodeTexWave'); wv.bands_direction='DIAGONAL'; wv.inputs['Scale'].default_value=260; tc=nt.nodes.new('ShaderNodeTexCoord'); L.new(tc.outputs['UV'],wv.inputs['Vector'])
bp=nt.nodes.new('ShaderNodeBump'); bp.inputs['Strength'].default_value=.06; bp.inputs['Distance'].default_value=.001; L.new(wv.outputs['Fac'],bp.inputs['Height']); L.new(bp.outputs['Normal'],b.inputs['Normal'])
me.materials.append(mt)
def area(loc,sx,sy,e):
    l=bpy.data.lights.new('l','AREA'); l.shape='RECTANGLE'; l.size=sx; l.size_y=sy; l.energy=e
    q=bpy.data.objects.new('l',l); sc.collection.objects.link(q); q.location=loc; q.rotation_euler=(-Vector(loc)).to_track_quat('-Z','Y').to_euler()
area((-2.7,-1.9,2.1),.8,2.8,120); area((2.6,-3.4,.2),.8,2.4,34); area((.4,-3.2,3),2.2,.4,26)
wd=bpy.data.worlds.new('w'); sc.world=wd; wd.use_nodes=True; wd.node_tree.nodes['Background'].inputs[0].default_value=(.9,.82,.8,1); wd.node_tree.nodes['Background'].inputs[1].default_value=.22
c=bpy.data.cameras.new('c'); c.type='ORTHO'; c.ortho_scale=1.9*max(1,asp); q=bpy.data.objects.new('c',c); sc.collection.objects.link(q); q.location=(0,-6,0); q.rotation_euler=(math.pi/2,0,0); sc.camera=q
bpy.ops.mesh.primitive_plane_add(size=9,location=(0,.012,0),rotation=(math.pi/2,0,0)); pl=bpy.context.object; pl.is_shadow_catcher=True
sc.render.film_transparent=True; sc.render.image_settings.color_mode='RGBA'
sc.render.engine='CYCLES'; sc.cycles.samples=S; sc.cycles.use_denoising=True; sc.render.resolution_x=w; sc.render.resolution_y=h; sc.view_settings.view_transform='Khronos PBR Neutral'
sc.render.filepath=out; bpy.ops.render.render(write_still=True)
