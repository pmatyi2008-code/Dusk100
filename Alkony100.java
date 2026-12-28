import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.instrument.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// Minecraft Java 26.4.1 only. Leave game files and simulation distance alone.
public final class Alkony100 implements ClassFileTransformer {
    record Limit(int index, String hash) {}
    static final Map<String, Limit> limits = Map.of(
        // Options constructor: high-memory end of the render distance slider
        "net/minecraft/client/Options", new Limit(77350,"005b0a5228e669c9f64002b785306809b93ab1f45451360f3a0fc0a8d8b9c662"),
        // ChunkMap.setServerViewDistance upper clamp
        "net/minecraft/server/level/ChunkMap", new Limit(65036,"3dc8d68401f896ce6f570a3f015081dd8c689a00903857698f702cc5f4ca4e64"),
        // DistanceManager constructor: PlayerTicketTracker maximum radius
        "net/minecraft/server/level/DistanceManager", new Limit(10017,"8a694700f725ef43871b73e3989567c054c9f3695a59fe2dd0a087d59a5d5eac"),
        // Ticket priorities use the radius as an index, including sentinel levels.
        "net/minecraft/server/level/ChunkTaskPriorityQueue", new Limit(5277,"e41c053c492eca57f9df75ac5cf3667cf77a7a6475d970dccb10b5b33b6b0eb4"),
        // First of six consecutive fog distance reads in updateBuffer(FogData).
        "net/minecraft/client/renderer/fog/FogRenderer", new Limit(10811,"00072f8079579e659b4ea421e2c5f761cac2b1ffcebe8658863f0f8071952294")
    );
    static final Set<String> loaded = ConcurrentHashMap.newKeySet();
    static boolean matches(byte[] data, Limit l) {
        try {
            return data != null && data.length > l.index && ((data[l.index-1]==16 && data[l.index]==32) || data[l.index]==(byte)0xb2 || (data[l.index]==43 && data[l.index+1]==(byte)180)) &&
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(l.hash);
        } catch(Exception e) { return false; }
    }
    public static void premain(String arg, Instrumentation inst) throws Exception {
        for(var item:limits.entrySet()) {
            try(var in=ClassLoader.getSystemResourceAsStream(item.getKey()+".class")) {
                if(in==null || !matches(in.readAllBytes(), item.getValue())) {
                    System.err.println("[Alkony100] Unsupported game build. Keeping original limits.");
                    return;
                }
            }
        }
        inst.addTransformer(new Alkony100());
    }
    public byte[] transform(ClassLoader cl,String name,Class<?> type,ProtectionDomain domain,byte[] data) {
        if(name==null) return null;
        Limit limit=limits.get(name);
        if(limit==null || !matches(data,limit)) return null;
        byte[] copy=data.clone();
        if (name.endsWith("/FogRenderer")) {
            // The checked 26.4.1 method stores partial ticks in slot 7, FogType in 9.
            ClassFile cf=ClassFile.of();
            var hook=MethodTypeDesc.ofDescriptor("(Lnet/minecraft/client/renderer/fog/FogData;Lnet/minecraft/client/Camera;FLnet/minecraft/world/level/material/FogType;)Lnet/minecraft/client/renderer/fog/FogData;");
            copy=cf.transformClass(cf.parse(data), ClassTransform.transformingMethodBodies(
                m->m.methodName().equalsString("setupFog"), (builder,e)->{
                    if(e instanceof Instruction ins && ins.opcode()==Opcode.ARETURN)
                        builder.aload(1).fload(7).aload(9).invokestatic(ClassDesc.of("HandLamp"),"frame",hook);
                    builder.with(e);
                }));
        } else if (name.endsWith("/ChunkTaskPriorityQueue")) {
            // In <clinit> use 104 slots (0..103) instead of MAX_LEVEL+2 (46).
            // Preserve instruction offsets and the original putstatic.
            byte[] count = {16,104,0,0,0};
            System.arraycopy(count,0,copy,limit.index,count.length);
        } else {
            copy[limit.index]=100;
        }
        loaded.add(name);
        System.out.println("[Alkony100] Loaded: "+name);
        return copy;
    }
}
