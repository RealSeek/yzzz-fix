package me.realseek.yzzzfix.mixin.enigmaticaddons;

import com.aizistral.enigmaticlegacy.brewing.AbstractBrewingRecipe;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/**
 * 修复 AbstractBrewingRecipe 构造方法中并发读写静态 HashMap 导致的竞态与 NPE。
 */
@Mixin(value = AbstractBrewingRecipe.class, remap = false)
public abstract class AbstractBrewingRecipeMixin {

    @Unique
    private static final Logger yzzzfix$LOG = LogManager.getLogger("YzzzFix:EnigmaticAddons");

    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/HashMap;containsKey(Ljava/lang/Object;)Z",
                    remap = false
            )
    )
    private boolean yzzzfix$skipUnsynchronizedContainsKey(HashMap<?, ?> map, Object key) {
        // 跳过无锁的 containsKey/get 分支，统一交由加锁的 put 重定向完成原子写入
        return false;
    }

    @SuppressWarnings("unchecked")
    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/HashMap;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                    remap = false
            )
    )
    private Object yzzzfix$synchronizedPut(HashMap<Object, Object> map, Object key, Object value) {
        synchronized (map) {
            Object existing = map.get(key);
            List<AbstractBrewingRecipe> list;
            if (existing instanceof List<?> existingList) {
                list = (List<AbstractBrewingRecipe>) existingList;
            } else {
                if (map.containsKey(key)) {
                    yzzzfix$LOG.warn("Corrupted recipeMap entry for key {}, replacing value: {}", key, existing);
                }
                list = Collections.synchronizedList(new ArrayList<>());
                map.put(key, list);
            }
            list.add((AbstractBrewingRecipe) (Object) this);
            return list;
        }
    }
}
