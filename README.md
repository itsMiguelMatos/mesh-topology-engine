# Mesh Topology Engine

**A closed edge list is not enough to certify a mesh**

A reconstruction tool exports a triangle mesh. Before passing it to a remesher, solid modeling operation or a printing pipeline, the host needs to know whether the indexed connectivity is coherent. Counting boundary edges is a good start, but it misses a particularly troublesome case: two closed shells touching at exactly one indexed vertex.

![The disconnected vertex link in the supplied fixture](docs/vertex-link.svg)

In `vertex-contact.obj`, two tetrahedra share vertex 0. Every edge has two incident faces. There are no boundary edges. Nevertheless, the neighborhood of the shared vertex is not a single surface disk. Its link consists of two disconnected cycles. This is why the library examines vertices as well as edges. The picture uses the actual coordinates and connectivity of the fixture; the link graph is shown separately because the mesh view hides the defect.

## Run an audit

```sh
java -jar dist/app.jar examples/vertex-contact.obj
```

```text
V=7 E=12 F=8 chi=3 components=2 boundaryLoops=0
boundary=[]
nonManifoldEdges=[]
windingConflicts=[]
nonManifoldVertices=[0]
closedConsistentlyWoundManifold=false
```

The complete output for the three sample meshes is in [audit.txt](docs/audit.txt). Vertex and face IDs in the report are zero-based, unlike positive OBJ indices. Requires Java 17 or later; rebuild with `build.bat` or `sh build.sh`.

## How the checks are performed

For a face (a, b, c), the input orientation yields three directed uses: a to b, b to c and c to a. Two triangles that share an edge contribute to the same unordered key.

```text
edgeKey(a, b) = (min(a, b), max(a, b))

1 incident face     boundary
2 incident faces    regular edge if directed oppositely
3 or more          non-manifold edge
```

`Topology.inspect()` stores each incidence with the face ID and the direction relative to that key. Using unordered keys without recording direction would hide flipped triangles. If exactly two incident faces traverse an edge in the same direction, the report records a winding conflict. It does not fix the faces or determine the outward direction of a shell.

The vertex check builds a different graph. For every triangle incident to vertex v, join its other two vertex IDs in the link graph of v. In a triangulated 2-manifold, an interior vertex has a link that is a single cycle; a boundary vertex has a single path.

```text
interior: all link degrees = 2, one connected component
boundary: two link degrees = 1, all others = 2,
          one connected component
```

Checking the degrees alone is insufficient: the two cycles in the example both satisfy degree two. The implementation uses a breadth-first traversal to verify connectivity. It reports vertex 0 even though the ordinary edge checks report no defects.

The same graph traversal is used for face components joined by shared edges. A contact only through a vertex is deliberately not considered a shared-edge connection. Boundary loops count connected boundary-edge components with degree two at every vertex; other boundary graphs are reported through their edges, not mislabeled as loops.

## Euler characteristic is a diagnostic, not a repair

```text
chi = V - E + F
```

V counts only used vertices, E counts unique unordered edges, and F counts accepted triangles. Repeated vertex indices and exactly zero-area triangles are reported and excluded. Duplicate faces are identified by their sorted vertex IDs, irrespective of orientation; only the first occurrence participates in the topology. This convention means the counts refer to the remaining combinatorial complex, not raw OBJ record totals. No change is written to the original file.

```text
fixture             V   E   F   chi  loops  bad vertex
closed tetrahedron  4   6   4    2     0       none
open square         4   5   2    1     1       none
touching shells     7  12   8    3     0       0
```

The value 2 for a tetrahedron is consistent with a sphere. It does not prove that an arbitrary input is a sphere: disconnected components, singularities and intersections require other checks. The value 3 for the touching shells is another indication that the topology needs investigation. The library does not derive genus from a potentially invalid mesh.

## Use before exporting or remeshing

```java
import io.miguelmatos.topology.*;
import java.nio.file.Path;

var report = Topology.inspect(ObjMesh.read(Path.of("scan.obj")));
if (!report.closedConsistentlyWoundManifold()) {
    System.out.println(report.nonManifoldVertices());
    System.out.println(report.boundary());
    System.out.println(report.windingConflicts());
}
```

A host can use these IDs to highlight the defective faces or vertices in its own viewport. The report is immutable. The mesh remains untouched. Maven coordinates: `io.miguelmatos:mesh-topology-engine:1.0.0`, or use the compiled JAR directly.

## Where the audit stops

Two distinct vertex IDs at the same coordinate remain distinct. The engine does not weld vertices. A pair of triangles may intersect geometrically without sharing IDs, or two valid closed shells may overlap in space; the combinatorial audit cannot detect that. Likewise, a consistently wound closed component may face inwards. The method `closedConsistentlyWoundManifold()` checks its named indexed-connectivity conditions, not solid validity, printability, a positive enclosed volume or the absence of self-intersections.

Only triangle OBJ faces are supported; polygon triangulation and geometric repair are left to a separate pipeline. Zero-area rejection is exact in floating-point arithmetic, not a robust tolerance-based predicate for nearly degenerate faces.

## Implementation and observations

The edge map is ordered, which makes the report stable by edge ID and costs O(F log F) for F accepted faces; vertex links and face adjacency use hash maps and sets. The connectivity passes are linear in the size of these graphs. Memory scales with the faces and their incidences. The provided fixtures were run locally. Additional checks reversed a tetrahedron face (three winding conflicts) and supplied a duplicate and a degenerate face (both reported). None of these checks requires a graphical interface.

`Topology.java` implements the audit, `ObjMesh.java` handles the restricted OBJ input, and `Main.java` prints the report. `Vec3.java` supports the exact zero-area check.

For context on practical mesh repair, see [CGAL Polygon Mesh Repair](https://doc.cgal.org/latest/PMP_Mesh_repair/), which distinguishes non-manifold edges and vertices and provides repair operations beyond this audit.

Compiled with JDK 21 targeting Java 17. Native Windows execution and Maven compilation were not checked.
