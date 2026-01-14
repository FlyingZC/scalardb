package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Sets;
import com.scalar.db.api.Selection.Conjunction;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

abstract class SelectionBuilder { // 抽象选择条件构建器基类，用于构建ScalarDB中的查询选择条件，提供WHERE子句的内部表示和转换逻辑

  static class Where { // WHERE子句的内部表示类，用于存储和管理条件表达式，支持AND和OR逻辑操作

    @Nullable ConditionalExpression condition; // 单个条件表达式，可能为null，用于存储初始条件或临时条件
    final Set<Set<ConditionalExpression>> conjunctions = new HashSet<>(); // 合取条件集合，存储AND逻辑组合的条件集合，每个内部Set代表一个AND组合
    final Set<Set<ConditionalExpression>> disjunctions = new HashSet<>(); // 析取条件集合，存储OR逻辑组合的条件集合，每个内部Set代表一个OR组合

    Where(ConditionalExpression condition) { // Where构造函数，初始化一个包含单个条件的WHERE子句对象
      this.condition = condition; // 将传入的条件表达式赋值给成员变量
    }

    void and(ConditionalExpression condition) { // AND操作方法，将单个条件表达式以AND逻辑添加到WHERE子句中
      checkNotNull(condition); // 检查传入的条件表达式不为null
      if (this.condition != null) { // 如果当前已有存储的单个条件
        disjunctions.add(ImmutableSet.of(this.condition)); // 将该单个条件转换为不可变集合并添加到析取集合中
        this.condition = null; // 清空单个条件，因为已转移到析取集合中
      }
      disjunctions.add(ImmutableSet.of(condition)); // 将新的条件表达式作为不可变集合添加到析取集合中，表示OR关系
    }

    void and(OrConditionSet orConditionSet) { // AND操作方法重载，将OR条件集合以AND逻辑添加到WHERE子句中
      checkNotNull(orConditionSet); // 检查传入的OR条件集合不为null
      if (this.condition != null) { // 如果当前已有存储的单个条件
        disjunctions.add(ImmutableSet.of(this.condition)); // 将该单个条件转换为不可变集合并添加到析取集合中
        this.condition = null; // 清空单个条件，因为已转移到析取集合中
      }
      disjunctions.add(orConditionSet.getConditions()); // 将OR条件集合中的所有条件添加到析取集合中
    }

    void and(Set<OrConditionSet> orConditionSets) { // AND操作方法重载，批量添加OR条件集合到WHERE子句中
      disjunctions.addAll( // 将所有OR条件集合添加到析取集合中
          orConditionSets.stream().map(OrConditionSet::getConditions).collect(Collectors.toSet())); // 使用流处理将每个OrConditionSet转换为条件集合并收集到Set中
    }

    void or(ConditionalExpression condition) { // OR操作方法，将单个条件表达式以OR逻辑添加到WHERE子句中
      if (this.condition != null) { // 如果当前已有存储的单个条件
        conjunctions.add(ImmutableSet.of(this.condition)); // 将该单个条件转换为不可变集合并添加到合取集合中
        this.condition = null; // 清空单个条件，因为已转移到合取集合中
      }
      conjunctions.add(ImmutableSet.of(condition)); // 将新的条件表达式作为不可变集合添加到合取集合中，表示AND关系
    }

    void or(AndConditionSet andConditionSet) { // OR操作方法重载，将AND条件集合以OR逻辑添加到WHERE子句中
      if (this.condition != null) { // 如果当前已有存储的单个条件
        conjunctions.add(ImmutableSet.of(this.condition)); // 将该单个条件转换为不可变集合并添加到合取集合中
        this.condition = null; // 清空单个条件，因为已转移到合取集合中
      }
      conjunctions.add(andConditionSet.getConditions()); // 将AND条件集合中的所有条件添加到合取集合中
    }

    void or(Set<AndConditionSet> andConditionSets) { // OR操作方法重载，批量添加AND条件集合到WHERE子句中
      conjunctions.addAll( // 将所有AND条件集合添加到合取集合中
          andConditionSets.stream() // 创建流处理
              .map(AndConditionSet::getConditions) // 将每个AndConditionSet映射为条件集合
              .collect(Collectors.toSet())); // 收集到Set中
    }
  }

  static ImmutableSet<Conjunction> getConjunctions(Where where) { // 静态方法，将Where对象转换为合取条件集合，用于生成最终的查询条件
    if (where.condition != null) { // 如果Where对象中还有单个条件未处理
      assert where.conjunctions.isEmpty() && where.disjunctions.isEmpty(); // 断言合取和析取集合都为空，确保数据一致性
      return ImmutableSet.of(Conjunction.of(where.condition)); // 将单个条件包装为Conjunction对象并返回不可变集合
    } else if (where.conjunctions.isEmpty()) { // 如果合取集合为空，说明只有析取条件
      return Sets.cartesianProduct(new ArrayList<>(where.disjunctions)).stream() // 计算析取集合的笛卡尔积，生成所有可能的AND组合
          .filter(conditions -> !conditions.isEmpty()) // 过滤掉空条件集合
          .map(Conjunction::of) // 将每个条件组合转换为Conjunction对象
          .collect(ImmutableSet.toImmutableSet()); // 收集为不可变集合并返回
    } else { // 如果合取集合不为空，直接使用合取条件
      return where.conjunctions.stream() // 创建合取集合的流
          .filter(conditions -> !conditions.isEmpty()) // 过滤掉空条件集合
          .map(Conjunction::of) // 将每个条件组合转换为Conjunction对象
          .collect(ImmutableSet.toImmutableSet()); // 收集为不可变集合并返回
    }
  }
}
