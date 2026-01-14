package com.scalar.db.util.groupcommit;

import java.util.List;

/**
 * An emittable interface to emit multiple values at once. // 一个可发射接口，用于一次性发射多个值
 *
 * @param <FULL_KEY> A full-key type that Emitter can interpret. // 完整键类型，Emitter 可以解释
 * @param <PARENT_KEY> A parent-key type that Emitter can interpret. // 父键类型，Emitter 可以解释
 * @param <V> A value type to be set to a slot. // 要设置到槽位的值类型
 */
public interface Emittable<PARENT_KEY, FULL_KEY, V> { // 定义一个泛型接口 Emittable，用于批量发射多个值，支持三种泛型类型：父键、完整键和值类型
  void emitNormalGroup(PARENT_KEY parentKey, List<V> values) throws Exception; // 发射普通组的方法，接收父键和值列表作为参数，可能抛出异常

  void emitDelayedGroup(FULL_KEY fullKey, V value) throws Exception; // 发射延迟组的方法，接收完整键和单个值作为参数，可能抛出异常
}
