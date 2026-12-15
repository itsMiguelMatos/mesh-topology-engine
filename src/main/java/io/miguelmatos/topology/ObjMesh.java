package io.miguelmatos.topology;
import java.nio.file.*;
import java.io.*;
import java.util.*;
/** Reads positions and triangular faces; retains original vertex IDs. */
public record ObjMesh(List<Vec3> vertices, List<Face> faces) {
    public record Face(int a,int b,int c) { public int[] ids(){return new int[]{a,b,c};} }
    public ObjMesh { vertices=List.copyOf(vertices);faces=List.copyOf(faces);for(Face f:faces)for(int i:f.ids())if(i<0||i>=vertices.size())throw new IllegalArgumentException("Vertex index out of range"); }
    public static ObjMesh read(Path file)throws IOException{
        var v=new ArrayList<Vec3>();var f=new ArrayList<Face>();int line=0;
        try(var reader=Files.newBufferedReader(file)){String raw;while((raw=reader.readLine())!=null){line++;String[] p=raw.split("#",2)[0].strip().split("\\s+");try{
            if(p[0].equals("v")){if(p.length!=4)throw new IllegalArgumentException("Expected XYZ vertex");v.add(new Vec3(Double.parseDouble(p[1]),Double.parseDouble(p[2]),Double.parseDouble(p[3])));}
            else if(p[0].equals("f")){if(p.length!=4)throw new IllegalArgumentException("Triangulate OBJ before importing");f.add(new Face(index(p[1],v.size()),index(p[2],v.size()),index(p[3],v.size())));}
        }catch(IllegalArgumentException e){throw new IOException("OBJ line "+line+": "+e.getMessage(),e);}}}
        return new ObjMesh(v,f);
    }
    private static int index(String token,int count){int i=Integer.parseInt(token.split("/",-1)[0]);int j=i>0?i-1:count+i;if(i==0||j<0||j>=count)throw new IllegalArgumentException("Invalid or forward vertex reference");return j;}
}
