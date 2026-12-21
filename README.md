![The banner logo for Repurposed Structures](https://user-images.githubusercontent.com/40846040/212383632-2d628e1a-a086-490f-8863-823210407626.png)

***

## COMPILEONLY MAVEN

For developers that want to add Repurposed Structures to their mod's workspace:

```gradle
repositories {
  maven {
     url "https://nexus.resourcefulbees.com/repository/telepathicgrunt/"
  }
}
```

&nbsp;

Don't forget to change &lt;modversion> with the actual latest version of this mod like `7.8.0` for example. (See older branches's README.md for their stuff)

```gradle
dependencies {
   ...
   NEOFORGE: 
     compileOnly fg.deobf("com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-neoforge")
     
   FABRIC/QUILT: 
     modCompileOnly "com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-fabric"
     
   ARCH COMMON MODULE: 
     modCompileOnly "com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-common"
}
```

&nbsp;

***

## IMPLEMENTATION MAVEN

For developers that want to add Repurposed Structures to their mod's workspace:

```gradle
repositories {
    maven {
     url "https://nexus.resourcefulbees.com/repository/telepathicgrunt/"
    }
    
    // Fabric only
    maven {
        url = 'https://api.modrinth.com/maven/'
        content {
            includeGroup 'maven.modrinth'
        }
    }
}
```

&nbsp;

Don't forget to change &lt;modversion> with the actual latest version of this mod like `7.8.0` for example. (See older branches's README.md for their stuff)

```gradle
dependencies {
   ...
   NEOFORGE: 
     implementation fg.deobf("com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-neoforge")
     
   FABRIC: 
     modImplementation "com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-fabric"
     modImplementation "maven.modrinth:midnightlib:1.5.7-fabric" 
   
   ARCH COMMON MODULE: 
     modCompileOnly "com.telepathicgrunt:RepurposedStructures:<modversion>+26.3-common"
}
```

-------

## Advanced Random Spread: multiple exclusion zones

A structure set using `repurposed_structures:advanced_random_spread` can optionally
specify `exclusion_zones` in its placement:

```json
{
  "type": "repurposed_structures:advanced_random_spread",
  "spacing": 40,
  "separation": 15,
  "salt": 12345,
  "exclusion_zones": [
    {"other_set": ["example:major"], "chunk_count": 7},
    {"other_set": ["example:villages"], "chunk_count": 5},
    {"other_set": "#example:secondary_sets", "chunk_count": 4},
    {"other_set": ["example:small", "example:ambient"], "chunk_count": 3}
  ]
}
```

Each zone checks its own inclusive square radius (1–64 chunks). `other_set`
uses the same structure-set holder syntax as `super_exclusion_zone`: a list of
structure sets or a structure-set tag. Targets can come from any namespace
and are resolved against the loaded registry. Only their placement is queried,
so a target's own placement guards apply, but its biome eligibility and actual
generated starts are not checked.

The first matching target excludes the candidate; overlapping zones do not
apply cumulatively. Keep references directed and acyclic, and use targets
for the intended dimension. A self-reference or a cycle encountered during
a new-zone check reports an error instead of recursing through that placement.
The check does not validate unrelated placement graphs.

An absent or empty list leaves old behavior unchanged. A nonempty list may
not be combined with `exclusion_zone` or `super_exclusion_zone` on the same
placement. Existing datapacks may continue using both legacy fields together.

-------

## Optional mineshaft write protection

Datapacks can populate the structure tag
`data/repurposed_structures/tags/worldgen/structure/mineshaft_protected.json`.
For example:

```json
{
  "replace": false,
  "values": ["minecraft:trial_chambers"]
}
```

The built-in tag is empty. Vanilla and RS mineshafts respect it; mineshafts
do not protect each other. The protection uses pieces of valid starts, not
candidate positions or whole structure sets. It applies only during worldgen
placement, not to existing blocks, and does not change placement, selection,
or the piece graph. A clipped passage can end at a protected piece; this is
not a guarantee of walkable connections. Saved piece boxes remain unchanged.
An auxiliary write into a neighbor is skipped if its protected reference is
outside the current generation step’s readable structure-start range.

-------

## YourKit

![https://www.yourkit.com/images/yklogo.png](https://www.yourkit.com/images/yklogo.png)

YourKit supports open source projects with innovative and intelligent tools
for monitoring and profiling Java and .NET applications.
YourKit is the creator of <a href="https://www.yourkit.com/java/profiler/">YourKit Java Profiler</a>,
<a href="https://www.yourkit.com/dotnet-profiler/">YourKit .NET Profiler</a>,
and <a href="https://www.yourkit.com/youmonitor/">YourKit YouMonitor</a>.

-------
