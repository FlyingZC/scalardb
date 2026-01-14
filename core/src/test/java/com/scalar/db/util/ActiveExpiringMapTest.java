package com.scalar.db.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.util.concurrent.Uninterruptibles;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

public class ActiveExpiringMapTest { // ActiveExpiringMap的工具类测试类，用于测试具有过期功能的Map的各种操作行为

  @Test
  public void getAndPut_ShouldBehaveCorrectly() { // 测试get和put方法的基本功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    // Act Assert
    activeExpiringMap.put("k1", "v1"); // 向map中插入键值对k1-v1
    activeExpiringMap.put("k2", "v2"); // 向map中插入键值对k2-v2
    activeExpiringMap.put("k3", "v3"); // 向map中插入键值对k3-v3

    assertThat(activeExpiringMap.get("k1")).isEqualTo(Optional.of("v1")); // 断言获取k1的值为v1
    assertThat(activeExpiringMap.get("k2")).isEqualTo(Optional.of("v2")); // 断言获取k2的值为v2
    assertThat(activeExpiringMap.get("k3")).isEqualTo(Optional.of("v3")); // 断言获取k3的值为v3
    assertThat(activeExpiringMap.get("k4")).isEqualTo(Optional.empty()); // 断言获取不存在的k4返回空Optional
  }

  @Test
  public void putIfAbsent_ShouldBehaveCorrectly() { // 测试putIfAbsent方法的条件插入功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 预先插入k1-v1

    // Act
    Optional<String> actual1 = activeExpiringMap.putIfAbsent("k1", "v2"); // 尝试插入已存在的k1，应返回旧值v1
    Optional<String> actual2 = activeExpiringMap.putIfAbsent("k2", "v2"); // 尝试插入不存在的k2，应返回空Optional

    // Assert
    assertThat(actual1).hasValue("v1"); // 断言第一次putIfAbsent返回了旧值v1
    assertThat(actual2).isEmpty(); // 断言第二次putIfAbsent返回空Optional
    assertThat(activeExpiringMap.get("k1")).isEqualTo(Optional.of("v1")); // 断言k1的值仍为v1未被覆盖
    assertThat(activeExpiringMap.get("k2")).isEqualTo(Optional.of("v2")); // 断言k2的值被成功插入为v2
  }

  @Test
  public void containsKey_ShouldBehaveCorrectly() { // 测试containsKey方法的键存在性检查功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v3"); // 插入k3-v3

    // Act Assert
    assertThat(activeExpiringMap.containsKey("k1")).isTrue(); // 断言k1存在
    assertThat(activeExpiringMap.containsKey("k2")).isTrue(); // 断言k2存在
    assertThat(activeExpiringMap.containsKey("k3")).isTrue(); // 断言k3存在
    assertThat(activeExpiringMap.containsKey("k4")).isFalse(); // 断言不存在的k4返回false
  }

  @Test
  public void containsValue_ShouldBehaveCorrectly() { // 测试containsValue方法的值存在性检查功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v2"); // 插入k3-v2，值v2被多个键共享

    // Act Assert
    assertThat(activeExpiringMap.containsValue("v1")).isTrue(); // 断言值v1存在
    assertThat(activeExpiringMap.containsValue("v2")).isTrue(); // 断言值v2存在
    assertThat(activeExpiringMap.containsValue("v3")).isFalse(); // 断言不存在的值v3返回false
  }

  @Test
  public void remove_ShouldBehaveCorrectly() { // 测试remove方法的删除功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v3"); // 插入k3-v3

    // Act
    Optional<String> actual1 = activeExpiringMap.remove("k2"); // 删除存在的k2，应返回v2
    Optional<String> actual2 = activeExpiringMap.remove("k4"); // 删除不存在的k4，应返回空Optional

    // Assert
    assertThat(actual1).hasValue("v2"); // 断言删除k2返回了值v2
    assertThat(actual2).isEmpty(); // 断言删除不存在的k4返回空Optional
    assertThat(activeExpiringMap.get("k1")).hasValue("v1"); // 断言k1仍存在
    assertThat(activeExpiringMap.get("k2")).isEmpty(); // 断言k2已被删除
    assertThat(activeExpiringMap.get("k3")).hasValue("v3"); // 断言k3仍存在
    assertThat(activeExpiringMap.get("k4")).isEmpty(); // 断言不存在的k4仍不存在
  }

  @Test
  public void keySet_ShouldBehaveCorrectly() { // 测试keySet方法的键集合视图功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v3"); // 插入k3-v3

    // Act Assert
    Set<String> keySet = activeExpiringMap.keySet(); // 获取键集合视图
    assertThat(keySet).contains("k1", "k2", "k3"); // 断言键集合包含k1、k2、k3

    keySet.remove("k2"); // 通过键集合视图删除k2
    assertThat(keySet).contains("k1", "k3"); // 断言键集合中k2已被移除
    assertThat(activeExpiringMap.keySet()).contains("k1", "k3"); // 断言原map中的k2也已被移除
  }

  @Test
  public void values_ShouldBehaveCorrectly() { // 测试values方法的值集合视图功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v3"); // 插入k3-v3
    activeExpiringMap.put("k4", "v4"); // 插入k4-v4

    // Act Assert
    Collection<String> values = activeExpiringMap.values(); // 获取值集合视图
    assertThat(values).containsExactly("v1", "v2", "v3", "v4"); // 断言值集合包含v1、v2、v3、v4

    values.remove("v3"); // 通过值集合视图删除v3
    assertThat(values).containsExactly("v1", "v2", "v4"); // 断言值集合中v3已被移除
    assertThat(activeExpiringMap.values()).containsExactly("v1", "v2", "v4"); // 断言原map中k3-v3也已被移除
    assertThat(activeExpiringMap.get("k1")).isEqualTo(Optional.of("v1")); // 断言k1仍存在
    assertThat(activeExpiringMap.get("k2")).isEqualTo(Optional.of("v2")); // 断言k2仍存在
    assertThat(activeExpiringMap.get("k3")).isEqualTo(Optional.empty()); // 断言k3已被删除
    assertThat(activeExpiringMap.get("k4")).isEqualTo(Optional.of("v4")); // 断言k4仍存在
  }

  @Test
  public void entrySet_ShouldBehaveCorrectly() { // 测试entrySet方法的键值对集合视图功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1
    activeExpiringMap.put("k2", "v2"); // 插入k2-v2
    activeExpiringMap.put("k3", "v3"); // 插入k3-v3
    activeExpiringMap.put("k4", "v4"); // 插入k4-v4

    // Act Assert
    Set<Map.Entry<String, String>> entries = activeExpiringMap.entrySet(); // 获取键值对集合视图
    assertThat(entries)
        .containsOnly(
            new AbstractMap.SimpleEntry<>("k1", "v1"), // 断言包含k1-v1
            new AbstractMap.SimpleEntry<>("k2", "v2"), // 断言包含k2-v2
            new AbstractMap.SimpleEntry<>("k3", "v3"), // 断言包含k3-v3
            new AbstractMap.SimpleEntry<>("k4", "v4")); // 断言包含k4-v4

    entries.remove(new AbstractMap.SimpleEntry<>("k3", "v3")); // 通过键值对集合视图删除k3-v3
    assertThat(entries)
        .containsOnly(
            new AbstractMap.SimpleEntry<>("k1", "v1"), // 断言包含k1-v1
            new AbstractMap.SimpleEntry<>("k2", "v2"), // 断言包含k2-v2
            new AbstractMap.SimpleEntry<>("k4", "v4")); // 断言包含k4-v4，k3-v3已移除
    assertThat(activeExpiringMap.entrySet())
        .containsOnly(
            new AbstractMap.SimpleEntry<>("k1", "v1"), // 断言原map中k1-v1仍存在
            new AbstractMap.SimpleEntry<>("k2", "v2"), // 断言原map中k2-v2仍存在
            new AbstractMap.SimpleEntry<>("k4", "v4")); // 断言原map中k3-v3已被移除
  }

  @Test
  public void updateExpirationTime_ShouldBehaveCorrectly() { // 测试updateExpirationTime方法的过期时间更新功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 插入k1-v1

    // Act
    ActiveExpiringMap<String, String>.ValueHolder valueBeforeUpdate =
        activeExpiringMap.getValueHolder("k1"); // 获取k1的ValueHolder对象
    assertThat(valueBeforeUpdate).isNotNull(); // 断言ValueHolder不为空
    long lastUpdateTimeBeforeUpdate = valueBeforeUpdate.getLastUpdateTime(); // 获取更新前的时间戳

    Uninterruptibles.sleepUninterruptibly(100, TimeUnit.MILLISECONDS); // 睡眠100毫秒

    activeExpiringMap.updateExpirationTime("k1"); // 更新k1的过期时间

    ActiveExpiringMap<String, String>.ValueHolder valueAfterUpdate =
        activeExpiringMap.getValueHolder("k1"); // 再次获取k1的ValueHolder对象
    assertThat(valueAfterUpdate).isNotNull(); // 断言ValueHolder不为空
    long lastUpdateTimeAfterUpdate = valueAfterUpdate.getLastUpdateTime(); // 获取更新后的时间戳

    // Assert
    assertThat(lastUpdateTimeAfterUpdate).isGreaterThan(lastUpdateTimeBeforeUpdate); // 断言更新后的时间戳大于更新前的时间戳
  }

  @Test
  public void computeIfAbsent_ShouldBehaveCorrectly() { // 测试computeIfAbsent方法的条件计算插入功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    // Act
    Optional<String> actual1 = activeExpiringMap.computeIfAbsent("k1", k -> "v1"); // k1不存在，执行计算函数插入v1
    Optional<String> actual2 = activeExpiringMap.computeIfAbsent("k1", k -> "v2"); // k1已存在，不执行计算函数，直接返回现有值

    // Assert
    assertThat(actual1).hasValue("v1"); // 断言第一次computeIfAbsent返回计算得到的v1
    assertThat(actual2).hasValue("v1"); // 断言第二次computeIfAbsent返回已存在的v1而非v2
    assertThat(activeExpiringMap.get("k1")).hasValue("v1"); // 断言k1的值为v1
  }

  @Test
  public void computeIfPresent_ShouldBehaveCorrectly() { // 测试computeIfPresent方法的条件计算更新功能
    // Arrange
    ActiveExpiringMap<String, String> activeExpiringMap =
        new ActiveExpiringMap<>(0, 0, (k, v) -> {}); // 创建过期时间为0的ActiveExpiringMap实例用于测试

    activeExpiringMap.put("k1", "v1"); // 预先插入k1-v1

    // Act
    Optional<String> actual1 = activeExpiringMap.computeIfPresent("k1", (k, v) -> "v2"); // k1存在，执行计算函数更新为v2
    Optional<String> actual2 = activeExpiringMap.computeIfPresent("k2", (k, v) -> "v3"); // k2不存在，不执行计算函数

    // Assert
    assertThat(actual1).hasValue("v2"); // 断言第一次computeIfPresent返回计算得到的v2
    assertThat(actual2).isEmpty(); // 断言第二次computeIfPresent返回空Optional
    assertThat(activeExpiringMap.get("k1")).hasValue("v2"); // 断言k1的值已更新为v2
    assertThat(activeExpiringMap.get("k2")).isEmpty(); // 断言k2仍不存在
  }
}
