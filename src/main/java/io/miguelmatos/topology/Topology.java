package io.miguelmatos.topology;
import java.util.*;
/** Combinatorial audit; does not weld vertices or detect geometric intersections. */
public final class Topology {
 public record Edge(int lo,int hi){public Edge{if(lo>=hi)throw new IllegalArgumentException("edge");}static Edge of(int a,int b){return new Edge(Math.min(a,b),Math.max(a,b));}}
 private record Use(int face,boolean forward){}
 private record FaceKey(int a,int b,int c){static FaceKey of(int[] ids){int[] v=ids.clone();Arrays.sort(v);return new FaceKey(v[0],v[1],v[2]);}}
 public record Report(int usedVertices,int edges,int faces,int euler,int faceComponents,int boundaryLoops,List<Edge> boundary,List<Edge> nonManifold,List<Edge> windingConflicts,List<Integer> nonManifoldVertices,List<Integer> degenerateFaces,List<Integer> duplicateFaces){
  public Report{boundary=List.copyOf(boundary);nonManifold=List.copyOf(nonManifold);windingConflicts=List.copyOf(windingConflicts);nonManifoldVertices=List.copyOf(nonManifoldVertices);degenerateFaces=List.copyOf(degenerateFaces);duplicateFaces=List.copyOf(duplicateFaces);}
  public boolean closedConsistentlyWoundManifold(){return faces>0&&boundary.isEmpty()&&nonManifold.isEmpty()&&windingConflicts.isEmpty()&&nonManifoldVertices.isEmpty()&&degenerateFaces.isEmpty()&&duplicateFaces.isEmpty();}
 }
 private static void link(Map<Integer,Set<Integer>> graph,int a,int b){graph.computeIfAbsent(a,k->new HashSet<>()).add(b);graph.computeIfAbsent(b,k->new HashSet<>()).add(a);}
 private static Set<Integer> component(Map<Integer,Set<Integer>> g,int start){var seen=new HashSet<Integer>();var q=new ArrayDeque<Integer>();q.add(start);seen.add(start);while(!q.isEmpty()){for(int v:g.getOrDefault(q.remove(),Set.of()))if(seen.add(v))q.add(v);}return seen;}
 private static boolean diskLink(Map<Integer,Set<Integer>> g){if(g.isEmpty())return false;int degreeOne=0;for(var s:g.values()){if(s.size()==1)degreeOne++;else if(s.size()!=2)return false;}return (degreeOne==0||degreeOne==2)&&component(g,g.keySet().iterator().next()).size()==g.size();}
 public static Report inspect(ObjMesh mesh){
  var edges=new TreeMap<Edge,List<Use>>(Comparator.comparingInt(Edge::lo).thenComparingInt(Edge::hi));var keys=new HashSet<FaceKey>();var bad=new ArrayList<Integer>();var duplicates=new ArrayList<Integer>();var links=new TreeMap<Integer,Map<Integer,Set<Integer>>>();var adj=new HashMap<Integer,Set<Integer>>();int count=0;
  for(int i=0;i<mesh.faces().size();i++){int[] v=mesh.faces().get(i).ids();if(v[0]==v[1]||v[1]==v[2]||v[0]==v[2]||mesh.vertices().get(v[1]).sub(mesh.vertices().get(v[0])).cross(mesh.vertices().get(v[2]).sub(mesh.vertices().get(v[0]))).norm()==0){bad.add(i);continue;}if(!keys.add(FaceKey.of(v))){duplicates.add(i);continue;}count++;adj.put(i,new HashSet<>());for(int j=0;j<3;j++){int a=v[j],b=v[(j+1)%3],c=v[(j+2)%3];Edge e=Edge.of(a,b);edges.computeIfAbsent(e,k->new ArrayList<>()).add(new Use(i,a==e.lo));link(links.computeIfAbsent(a,k->new HashMap<>()),b,c);}}
  var boundary=new ArrayList<Edge>();var non=new ArrayList<Edge>();var winding=new ArrayList<Edge>();var bg=new HashMap<Integer,Set<Integer>>();
  for(var entry:edges.entrySet()){Edge e=entry.getKey();var u=entry.getValue();if(u.size()==1){boundary.add(e);link(bg,e.lo,e.hi);}else{if(u.size()>2)non.add(e);else if(u.get(0).forward==u.get(1).forward)winding.add(e);for(int j=1;j<u.size();j++)link(adj,u.get(0).face,u.get(j).face);}}
  var badVertices=new ArrayList<Integer>();links.forEach((v,g)->{if(!diskLink(g))badVertices.add(v);});
  int loops=0,components=0;var seen=new HashSet<Integer>();for(int v:bg.keySet())if(!seen.contains(v)){var c=component(bg,v);seen.addAll(c);if(c.stream().allMatch(x->bg.get(x).size()==2))loops++;}seen.clear();for(int f:adj.keySet())if(!seen.contains(f)){seen.addAll(component(adj,f));components++;}
  return new Report(links.size(),edges.size(),count,links.size()-edges.size()+count,components,loops,boundary,non,winding,badVertices,bad,duplicates);
 }
}
