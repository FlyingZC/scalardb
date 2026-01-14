package com.scalar.db.util.groupcommit;

import com.google.common.base.MoreObjects;
import javax.annotation.concurrent.Immutable;

/**
 * A key manipulator which contains logics how to treat keys. // 键操作器接口,包含如何处理键的逻辑,用于Group Commit机制中管理不同类型的键
 *
 * @param <PARENT_KEY> A key type to NormalGroup which contains multiple slots and is // NormalGroup的父键类型,NormalGroup包含多个槽位并执行批量提交
 *     group-committed.
 * @param <CHILD_KEY> A key type to slot in NormalGroup which can contain a value ready to commit. // NormalGroup中槽位的子键类型,可以包含准备提交的值
 * @param <FULL_KEY> A key type to DelayedGroup which contains a single slot and is // DelayedGroup的完整键类型,DelayedGroup包含单个槽位并执行单次提交
 *     singly-committed.
 * @param <EMIT_PARENT_KEY> A parent-key type that Emitter can interpret. // Emitter可以解释的父键类型,用于实际提交操作
 * @param <EMIT_FULL_KEY> A full-key type that Emitter can interpret. // Emitter可以解释的完整键类型,用于实际提交操作
 */
@Immutable // 标记此接口的实现类应该是不可变的,确保线程安全
public interface GroupCommitKeyManipulator< // Group Commit键操作器接口,定义了如何生成、转换和操作不同类型的键,是Group Commit机制的核心抽象
    PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY> { // 泛型参数定义:父键、子键、完整键、可发射的父键、可发射的完整键
  class Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> { // 内部键容器类,用于封装父键、子键和完整键三种键类型,便于统一传递和管理
    public final PARENT_KEY parentKey; // NormalGroup的父键,用于标识一个包含多个槽位的组
    public final CHILD_KEY childKey; // NormalGroup中槽位的子键,用于标识组内的单个槽位
    public final FULL_KEY fullKey; // DelayedGroup的完整键,用于标识包含单个槽位的延迟组

    public Keys(PARENT_KEY parentKey, CHILD_KEY childKey, FULL_KEY fullKey) { // Keys构造函数,初始化父键、子键和完整键
      this.parentKey = parentKey; // 将传入的父键赋值给成员变量
      this.childKey = childKey; // 将传入的子键赋值给成员变量
      this.fullKey = fullKey; // 将传入的完整键赋值给成员变量
    }

    @Override
    public String toString() { // 重写toString方法,提供友好的字符串表示,便于调试和日志输出
      return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串
          .add("parentKey", parentKey) // 添加父键到字符串构建器
          .add("childKey", childKey) // 添加子键到字符串构建器
          .add("fullKey", fullKey) // 添加完整键到字符串构建器
          .toString(); // 生成最终的字符串表示
    }
  }

  PARENT_KEY generateParentKey(); // 生成父键方法,用于创建NormalGroup的标识键,该键将包含多个槽位

  FULL_KEY fullKey(PARENT_KEY parentKey, CHILD_KEY childKey); // 组合生成完整键方法,根据父键和子键生成DelayedGroup的完整键

  boolean isFullKey(Object obj); // 判断对象是否为完整键方法,用于区分NormalGroup的键和DelayedGroup的键

  Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> keysFromFullKey(FULL_KEY fullKey); // 从完整键解析出键集合方法,将完整键分解为父键、子键和完整键的封装对象

  EMIT_FULL_KEY emitFullKeyFromFullKey(FULL_KEY fullKey); // 将完整键转换为Emitter可识别的完整键方法,用于实际提交操作

  EMIT_PARENT_KEY emitParentKeyFromParentKey(PARENT_KEY parentKey); // 将父键转换为Emitter可识别的父键方法,用于实际提交操作
}
