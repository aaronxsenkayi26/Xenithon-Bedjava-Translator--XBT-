# Plans for Xenithon Bedjava Translator

## Purpose

The **Xenithon Bedjava Translator** is a server-sided tool used to make Java servers compatible with Bedrock users. It translates binaries, compiled code, and source code into something that the Bedrock client can understand.

## Main Capabilities

- Translation of java code to bedrock code.

- Understands resource packs, shaders, and mods.

- Architecture is heavily capable of doing the required task.

- Should parse & understand all of the required languages.

## Mod Loader Compatibility Notice

- The Xenithon Developers of this code have decided to make this a Neoforge & Forge-based mod, that goes into a server's mod folder as a `.jar` file. We specifically made this for a server that runs primarily Neoforge 1.21.1, with a few Forge mods that get translated through a dedicated connector. Sorry for the inconvenience, I would recommend studying this source code & maybe implement/edit some of this yourself by cloning this repository.

> Extras: Can understand & parse: `.mrpack`, `.jar`, `.json`, `.dat`, `.zip`, `.txt`, `.nbt`, `.dll`, `.class`, `.lock`, `.png`, `.input`,`.json5`, `.log`, `.h`, `.glsl`, `.fsh`, `.java`, `.cpp`, `.molang`, `.material`, `.ts`, `.vsh`, `.mcfunction`, `.hpp`, `.asm`, `.s`, `.c`, `.kt`, `.scala`, `.groovy`, `.clj`, `.rs`, & `.toml`.

## Known False Positives Notice

- The developers of this code have indicated that there were several java errors that were false positives. These should be disregarded and should not affect the usage or initiation of this project itself.

## Additional Notice

- Some parts of the full code have been hidden by the .gitignore because our developers wanted to hide personal information.

## File Comments & Purposes

### 1. Root & Config (com.xenithon.xbt & config/)

- **XBTConfig.java**: Loads, validates, and auto-generates default settings from config.yml (Bedrock UDP port, target NeoForge 1.21.1 server IP/port, MOTD, max players, console pack size limits, and per-mod translation toggles). Handles FileNotFoundException (creates default config.yml if missing), IllegalArgumentException (invalid port/IP range), and YAML parsing errors.

- **XBTMain.java**: Annotated with NeoForge @Mod("xbt") entry point. Waits until ServerStartingEvent (after NeoForge and any Forge compatibility connector have finished transforming and registering all mods) to load XBTConfig, pull merged block states, items, entities, and custom payload channels from NeoForge 1.21.1 BuiltInRegistries alongside ModJarScanner, build the Bedrock .mcpack via BedrockPackBuilder, and start BedrockListener (UDP/RakNet) and JavaUpstreamClient. Handles IOException (config/pack generation failure), BindException (UDP port 19132 already in use), and ServerStoppingEvent cleanup to close active PlayerSessions gracefully.

### 2. Network (network/)

- **AuthHandler.java**: Verifies Minecraft: Bedrock Edition Xbox Live / Microsoft JWT login chains, generates deterministic Floodgate-style offline UUIDs and skin/profile data for Bedrock players, and injects them safely into the NeoForge 1.21.1 server login pipeline without requiring a paid Java Edition account. Handles JoseException or JwtException (invalid/expired Xbox Live token signatures), IOException (certificate fetch failure), and spoofing protection so players cannot forge another player's UUID.

- **BedrockListener.java**: Listens for incoming Minecraft: Bedrock Edition client connections over RakNet/UDP on a Netty event loop, responds to RakNet MOTD pings, and spawns a PlayerSession per client. Handles SocketException, BindException, and malformed/corrupted UDP datagrams without crashing the listener loop; must be thread-safe for concurrent client joins.

- **JavaUpstreamClient.java**: Opens and manages a non-blocking TCP or local Netty loopback connection per PlayerSession to the host Minecraft: Java Edition (NeoForge 1.21.1) server, handling handshake, encryption, Zlib compression, and login states. Handles ConnectException, SocketTimeoutException, UnknownHostException, and DataFormatException (corrupt Zlib packet decompression), notifying the Bedrock client on disconnect.

- **PacketCodec.java**: Low-level stateless binary utility for Minecraft network protocols: reads/writes VarInts (max 5 bytes), VarLongs (max 10 bytes), UTF-8 strings, big-endian (Java) and little-endian (Bedrock) primitives, and ByteBuf slices. Handles IndexOutOfBoundsException (truncated packet buffer), IllegalArgumentException (VarInt/VarLong exceeds max byte length), and UnsupportedEncodingException.

#### 2a. Packet (network/packet)

- **ResourcePackChunkDataPacket.java**: Encodes the Bedrock ResourcePackChunkDataPacket (Server to Client): writes pack UUID_version, zero-based chunk index, byte offset in file, chunk byte length, and raw binary payload slice from the .mcpack. Handles IndexOutOfBoundsException (chunk index/offset exceeds pack file size), NullPointerException (null byte array), and ByteBuf overflow.

- **ResourcePackChunkRequestPacket.java**: Decodes the Bedrock ResourcePackChunkRequestPacket (Client to Server): reads the requested pack UUID_version string and integer chunk index so ResourcePackPusher can send the matching ResourcePackChunkDataPacket. Handles IndexOutOfBoundsException (truncated packet), IllegalArgumentException (negative or out-of-range chunk index), and rate-limiting duplicate chunk requests.

- **ResourcePackClientResponsePacket.java**: Decodes the Bedrock ResourcePackClientResponsePacket (Client to Server): parses response status (1=REFUSED, 2=SEND_PACKS, 3=HAVE_ALL_PACKS, 4=COMPLETED) and the list of requested pack UUID_version strings. Handles IndexOutOfBoundsException (truncated packet payload), IllegalArgumentException (unknown response status byte), and disconnects cleanly if the client refuses required packs.

- **ResourcePackDataInfoPacket.java**: Encodes the Bedrock ResourcePackDataInfoPacket (Server to Client): sends pack UUID_version, max chunk size (e.g., 1048576 bytes), total chunk count, total compressed file size, SHA-256 hash bytes, and pack type. Handles ArithmeticException (division by zero if chunkSize <= 0), IllegalArgumentException (invalid SHA-256 length != 32 bytes), and ByteBuf write errors.

- **ResourcePacksInfoPacket.java**: Encodes the Bedrock ResourcePacksInfoPacket (Server to Client): sends mustAccept flag, scripting/addon flags, and metadata (UUID, version, size in bytes, content key, subpack name) for every generated .mcpack. Handles NullPointerException (null pack list), IllegalArgumentException (invalid UUID/version string), and ByteBuf write overflow via PacketCodec.

- **ResourcePackStackPacket.java**: Encodes the Bedrock ResourcePackStackPacket (Server to Client): sends forced pack acceptance flag, ordered behavior/resource pack UUIDs and versions, and base game version string once all packs are downloaded. Handles NullPointerException (null pack UUID/version list), IllegalArgumentException (malformed UUID format), and ByteBuf write overflow.

### 3. Session (session/)

- **PlayerSession.java**: Thread-safe per-player state container bridging one Bedrock client to one Java upstream connection: maps Java and Bedrock entity IDs, open containers/GUIs, player abilities, active mod UI forms, and control device type (touch, controller, or keyboard). Handles NullPointerException (packets arriving before login completes), IllegalStateException (writing to a closed channel), and clean resource disposal on disconnect.

- **WorldCache.java**: Thread-safe per-session or shared spatial cache storing loaded chunk columns, block state palettes, block entities, and spawned entities in RAM for accurate delta updates. Handles OutOfMemoryError prevention via chunk eviction on player dimension change/unload, and ArrayIndexOutOfBoundsException on out-of-range block coordinates.

### 4. Translator (translator/)

- **BedrockToJava.java**: Translates inbound Bedrock client packets (movement, block breaking/placing, inventory transactions, and JSON UI Form responses for modded machines) into valid Java Edition 1.21.1 packets. Handles NumberFormatException or JsonParseException on malformed Bedrock UI form responses, and rate-limiting/validation to prevent invalid packet kicks from the Java server.

- **JavaToBedrock.java**: Translates inbound Java server packets (chunks, entities, inventories, Data Components, and custom channels from Create, TaCZ, Farmer's Delight, AE2, Xaero's, SecurityCraft, JEI, and Essential) into Bedrock packets. Handles UnsupportedOperationException or unmapped packet fallbacks (drops/logs safely instead of disconnecting the player) and IOException during NBT/component decoding.

- **PacketRegistry.java**: Immutable bidirectional registry mapping Java Edition 1.21.1 packet IDs and NeoForge/Forge custom payload channels to Bedrock Edition packet IDs and handler lambdas. Handles duplicate packet ID registration conflicts (IllegalStateException) and safe fallback logging for unknown/unmapped modded packet IDs.

### 5. Registry (registry/)

- **BlockMapper.java**: Fast lookup mapper converting Java vanilla and modded block states (from blocks.json, NeoForge BuiltInRegistries, and ModJarScanner) into Bedrock runtime block IDs, falling back to visually similar vanilla blocks if unmapped. Handles JsonSyntaxException and IOException during mapping load, and missing block state properties without throwing NullPointerException.

- **EntityMapper.java**: Maps Java mobs, projectiles, and dynamic mod entities (Create contraptions, TaCZ bullets/vehicles, loaded from entities.json and live registries) to Bedrock entity identifiers, hitboxes, and metadata flags. Handles ClassCastException on unexpected entity metadata types and safe fallback rendering (e.g., armor stand or minecart proxy) for unsupported custom entities.

- **ItemMapper.java**: Converts Java vanilla and modded items plus 1.21.1 Data Components/NBT (from items.json and live registries) into Bedrock item IDs, custom item tags, and lore text. Handles IOException during NBT/component parsing, missing item textures, and fallback mapping to a placeholder item when an unknown modded item is encountered.

### 6. Mod Support (modsupport/)

- **BedrockPackBuilder.java**: Auto-generates and packages a valid Bedrock Resource Pack and Behavior Pack (.mcpack) containing manifest.json, converted .png textures, block/item definitions, and shader lighting configs, keeping pack size optimized for console memory limits. Handles IOException during zip packaging, invalid/corrupt PNG dimensions, and duplicate UUID/identifier collisions across multiple scanned mods.

- **ModJarScanner.java**: Scans the server mods and resourcepacks directories using the parsers package to extract block/item registries, textures, and custom network channels from Create, TaCZ, Farmer's Delight, AE2, Xaero's, SecurityCraft, JEI, and Essential across both NeoForge and Forge connector jars. Handles IOException, ZipException (corrupted .jar/.mrpack), SecurityException (unreadable file permissions), and skips any file ending in .disabled, .lock, or .bak.

### 7. Parsers (parsers/ — covers all 37 file suffixes)

- **ArchiveHandler.java**: Streams and extracts archive entries (.mrpack, .jar, .zip) in memory without disk bloat; automatically detects and skips inactive files ending in .disabled. Handles ZipException, EOFException (truncated/corrupt archives), IOException, and Zip-Slip path traversal security checks (SecurityException).

- **AssetShaderConverter.java**: Reads textures, shaders, and Bedrock behavior/scripting assets (.png, .glsl, .fsh, .vsh, .material, .molang, .mcfunction, .ts) and converts compatible assets/lighting configs for Bedrock packs. Handles IIOException (unreadable/corrupt PNG images), UnsupportedOperationException (incompatible OpenGL GLSL features), and syntax validation warnings for Molang/mcfunction.

- **BytecodeBinaryInspector.java**: Inspects compiled JVM bytecode (.class via ASM) and native binary headers (.dll) without executing untrusted code to extract both NeoForge (net.neoforged) and legacy Forge (net.minecraftforge) registry keys and custom packet channel IDs when scanning mixed mod environments. Handles IllegalArgumentException or ArrayIndexOutOfBoundsException (unsupported Java class file version or connector-transformed bytecode) and IOException.

- **DataFormatParser.java**: Parses structured configs, world saves, and text files (.json, .json5, .toml, .nbt, .dat, .txt, .input, .rpo); ignores .lock and .bak files and routes diagnostic output to .log. Handles JsonParseException, TomlParsingException, IOException, EOFException (corrupt Gzip/uncompressed NBT), and MalformedInputException on non-UTF-8 text.

- **SourceCodeScanner.java**: Read-only static scanner that indexes uncompiled source and native header files (.java, .kt, .scala, .groovy, .clj, .c, .cpp, .h, .hpp, .rs, .asm, .s) when present in mod source jars or datapacks. Handles IOException, UnmappableCharacterException, and large-file memory guards (skips files exceeding configured size limit).

### 8. Resources (resources/)

- **config.yml**: Default runtime configuration for Xenithon Bedjava Translator (XBT): Bedrock UDP port (19132), target NeoForge 1.21.1 server address/port (25565), console pack size limits, Floodgate/Xbox auth settings, and per-mod translation flags.

#### 8a. Mappings (resources/mappings)

- **blocks.json**: Lookup table mapping Java Edition 1.21.1 vanilla and NeoForge/Forge modded block states (Create, AE2, Farmer's Delight, SecurityCraft) to Bedrock Edition runtime block IDs and fallback blocks.

- **entities.json**: Lookup table mapping Java Edition 1.21.1 vanilla and NeoForge/Forge modded entities (Create contraptions, TaCZ projectiles/vehicles) to Bedrock Edition entity identifiers, hitboxes, and proxy models.

- **items.json**: Lookup table mapping Java Edition 1.21.1 vanilla and NeoForge/Forge modded items and Data Components (TaCZ guns/ammo, AE2 cells, Farmer's Delight food) to Bedrock Edition item identifiers and icons.

#### 8b. Mod Metadata (resources/META-INF)

- **neoforge.mods.toml**: NeoForge 1.21.1 mod descriptor file declaring modId ("xbt"), version, displayName ("Xenithon Bedjava Translator"), serverSideOnly=true flag, and optional/after load ordering dependencies for the Forge compatibility connector, Create, Timeless and Classics Zero, Farmer's Delight, Applied Energistics 2, Xaero's, SecurityCraft, JEI, and Essential so XBT initializes last after all Forge and NeoForge registries are finalized.

#### 8c. Schemas & Configuration (resources/schemas)

- **mod_packet_hooks.toml**: Custom NeoForge and Forge network channel IDs, Bedrock JSON UI form layouts, mobile/console keybind triggers, and NBT translation rules for Create, TaCZ, Farmer's Delight, AE2, Xaero's, SecurityCraft, JEI, and Essential.

- **supported_suffixes.json**: Master registry of all 37 file suffixes (.mrpack, .jar, .json, .dat, .zip, .txt, .nbt, .dll, .class, .lock, .png, .input, .bak, .json5, .log, .h, .glsl, .fsh, .java, .cpp, .molang, .material, .ts, .vsh, .mcfunction, .hpp, .asm, .s, .c, .kt, .scala, .groovy, .clj, .rs, .toml, .disabled, .rpo) and their assigned parser actions.

### 9. Root Gradle Build Files (Xenithon Bedjava Translator (XBT)/)

- **build.gradle**: NeoForge 1.21.1 Gradle build script (using ModDevGradle or NeoGradle) targeting Java 21, configuring Maven repositories (NeoForged, Maven Central, Modrinth/CurseMaven), shading or jar-in-jar bundling external libraries (Cloudburst RakNet, Netty, ASM, Gson, NightConfig, SnakeYAML, and JWT/Nimbus JOSE), and packaging the compiled server-side XBT .jar for the server mods folder. Handles dependency resolution conflicts, duplicate META-INF entries during shading, and Java 21 toolchain enforcement.

- **settings.gradle**: Gradle project root configuration defining the rootProject.name ("Xenithon-Bedjava-Translator") and configuring pluginManagement repositories (Gradle Plugin Portal, NeoForged Maven, Maven Central) so the NeoForge 1.21.1 build plugin resolves cleanly before build.gradle executes.
