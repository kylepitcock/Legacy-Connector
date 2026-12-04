package org.kylepitcock.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.jupiter.api.Test;

class LegacyModsIdentityTest {
    private static LegacyModRecord mod(String version,String id,String dependencies){var meta=new JsonObject();meta.addProperty("modernId",id.toLowerCase(Locale.ROOT));meta.addProperty("dependencies",dependencies);return new LegacyModRecord(version,id,"example.Main",null,null,meta);}
    private static Field field(String name)throws Exception{var f=LegacyMods.class.getDeclaredField(name);f.setAccessible(true);return f;}
    @SuppressWarnings("unchecked") private static void withMods(List<LegacyModRecord> mods,Runnable proof)throws Exception{
        var all=(List<LegacyModRecord>)field("MODS").get(null);var byId=(Map<String,LegacyModRecord>)field("BY_LEGACY_ID").get(null);var previous=new ArrayList<>(all);var ids=new HashMap<>(byId);
        try{all.clear();byId.clear();for(var mod:mods)LegacyMods.add(mod);proof.run();}finally{all.clear();all.addAll(previous);byId.clear();byId.putAll(ids);}
    }
    @Test void bothCopiesRunAndDependenciesResolveWithinTheirOwnVersion()throws Exception{
        var beta=mod("b1.7.3","Shared","");var forge=mod("1.7.10","shared","");var betaConsumer=mod("b1.7.3","aaa","after:shared");var forgeConsumer=mod("1.7.10","AAA","required-after:Shared");
        withMods(List.of(betaConsumer,forgeConsumer,beta,forge),()->{var ordered=LegacyMods.ordered();assertEquals(List.of(beta,betaConsumer,forge,forgeConsumer),ordered);assertSame(beta,LegacyMods.byLegacyId("SHARED","b1.7.3"));assertSame(forge,LegacyMods.byLegacyId("Shared","1.7.10"));assertNull(LegacyMods.byLegacyId("shared","1.12.2"));});
    }
    @Test void exactForwardedVersionWinsBeforeCompatibleFamily()throws Exception{
        var old=mod("1.6.4","Shared","");var current=mod("1.7.10","shared","");
        withMods(List.of(old,current),()->{assertEquals(2,LegacyMods.ordered().size());assertSame(old,LegacyMods.byLegacyId("shared","1.6.4"));assertSame(current,LegacyMods.byLegacyId("shared","1.7.10"));assertSame(current,LegacyMods.byLegacyId("shared","1.5.2"));});
    }
    @Test void existingSameVersionDuplicateAndDependencySemanticsStayStable()throws Exception{
        var previous=mod("1.7.10","shared","");var latest=mod("1.7.10","SHARED","");var user=mod("1.7.10","aaa","after:shared@1.0");
        withMods(List.of(previous,latest,user),()->assertEquals(List.of(latest,user),LegacyMods.ordered()));
    }
    @Test void requiredBeforeDependencyRunsBeforeItsTarget()throws Exception{
        var consumer=mod("1.12.2","aaa_consumer","required-before:library@[1.0,)");
        var library=mod("1.12.2","library","");
        withMods(List.of(consumer,library),()->assertEquals(List.of(consumer,library),LegacyMods.ordered()));
    }
    @Test void requiredAfterDependencyRunsBeforeDependent()throws Exception{
        var dependent=mod("1.12.2","aaa_dependent","required-after:library@[1.0,)");
        var library=mod("1.12.2","library","");
        withMods(List.of(dependent,library),()->assertEquals(List.of(library,dependent),LegacyMods.ordered()));
    }
    @Test void wildcardGroupsRespectFmlPhasesAndKeepPeers() throws Exception {
        var middle=mod("1.12.2","zzz_machine","");
        var earlier=mod("1.12.2","aaa_first","before:*");
        var late=mod("1.12.2","aaa_late","after:*");
        var peer=mod("1.12.2","bbb_late","after:*");
        var peerFirst=mod("1.12.2","bbb_first","before:*");
        var otherFamily=mod("1.7.10","aaa_17","");
        withMods(List.of(late,middle,peerFirst,otherFamily,peer,earlier),()->{
            var order=LegacyMods.ordered();
            assertTrue(order.indexOf(earlier)<order.indexOf(middle));
            assertTrue(order.indexOf(peerFirst)<order.indexOf(middle));
            assertTrue(order.indexOf(middle)<order.indexOf(late));
            assertTrue(order.indexOf(middle)<order.indexOf(peer));
            assertEquals(6,order.size());
            assertTrue(order.indexOf(otherFamily)<order.indexOf(middle), "other runtime family retains independent stable priority");
        });
    }
    @Test void namedEdgesWithinWildcardGroupStillApply() throws Exception {
        var lateFirst=mod("1.12.2","aaa_late","after:*;after:zzz_late");
        var lateSecond=mod("1.12.2","zzz_late","after:*");
        var middle=mod("1.12.2","machine","");
        withMods(List.of(lateFirst,lateSecond,middle),()->assertEquals(List.of(middle,lateSecond,lateFirst),LegacyMods.ordered()));
    }
    @Test void wildcardDoesNotOrderOtherRuntimeFamilies() throws Exception {
        var late=mod("1.12.2","aaa_late","after:*");
        var ordinary=mod("1.12.2","zzz_12","");
        var other=mod("1.7.10","bbb_17","");
        withMods(List.of(late,ordinary,other),()->assertEquals(List.of(other,ordinary,late),LegacyMods.ordered()));
    }

    @Test void afterWildcardRunsIntegrationAfterMachineInitialization() throws Exception {
        var integration=mod("1.12.2","unidict","required-after:wanionlib@[1.12.2-2.5,);after:*");
        var library=mod("1.12.2","wanionlib","");
        var machine=mod("1.12.2","industrialforegoing","");
        withMods(List.of(integration,library,machine),()->{
            var order=LegacyMods.ordered();
            assertTrue(order.indexOf(machine)<order.indexOf(integration));
            assertTrue(order.indexOf(library)<order.indexOf(integration));
        });
    }
    @Test void contradictoryWildcardDeclarationsDoNotDropMods() throws Exception {
        var conflict=mod("1.12.2","conflict","after:*;before:machine");
        var machine=mod("1.12.2","machine","");
        withMods(List.of(conflict,machine),()->{
            var order=LegacyMods.ordered();
            assertEquals(2,order.size());
            assertTrue(order.containsAll(List.of(conflict,machine)));
        });
    }

    @Test void wildcardCycleDoesNotDiscardDownstreamNamedOrder() throws Exception {
        var malformed=mod("1.12.2","aaa_cycle","before:*;after:missing");
        var target=mod("1.12.2","bbb_target","");
        var prerequisite=mod("1.12.2","zzz_prerequisite","before:bbb_target");
        withMods(List.of(target,malformed,prerequisite),()->{
            var order=LegacyMods.ordered();
            assertEquals(List.of(malformed,prerequisite,target),order);
        });
    }
    @Test void multiModCyclePreservesOutgoingAndIndependentEdges() throws Exception {
        var a=mod("1.12.2","aaa_cycle","after:bbb_cycle");
        var b=mod("1.12.2","bbb_cycle","after:aaa_cycle");
        var late=mod("1.12.2","ccc_late","after:zzz_middle");
        var middle=mod("1.12.2","zzz_middle","after:aaa_cycle");
        var independent=mod("1.12.2","ddd_independent","");
        withMods(List.of(late,b,independent,middle,a),()->{
            var order=LegacyMods.ordered();
            assertEquals(5,order.size());
            assertTrue(order.indexOf(a)<order.indexOf(middle));
            assertTrue(order.indexOf(middle)<order.indexOf(late));
            assertTrue(order.indexOf(a)<order.indexOf(b), "stable order within cyclic component");
        });
    }

}
