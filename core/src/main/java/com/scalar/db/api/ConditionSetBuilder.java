package com.scalar.db.api;

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

public class ConditionSetBuilder { // 条件集构建器类，用于构建 AndConditionSet（与条件集）或 OrConditionSet（或条件集），采用建造者模式提供流畅的 API

  /**
   * Returns a builder object to build a {@code AndConditionSet} or {@code OrConditionSet}. // 返回一个构建器对象，用于构建 AndConditionSet 或 OrConditionSet 条件集
   *
   * @param condition a conditional expression to build a {@code AndConditionSet} or {@code // 用于构建 AndConditionSet 或 OrConditionSet 的条件表达式
   *     OrConditionSet}. // 条件表达式
   * @return a builder object // 返回构建器对象
   */
  public static AndOrConditionSetBuilder condition(ConditionalExpression condition) { // 静态工厂方法，从单个条件表达式开始创建构建器，支持后续链式调用添加或/与条件
    return new AndOrConditionSetBuilder(ImmutableSet.of(condition)); // 创建 AndOrConditionSetBuilder 实例，使用不可变集合存储初始条件
  }

  /**
   * Returns a builder object to build a {@code AndConditionSet}. // 返回一个构建器对象，用于构建 AndConditionSet（与条件集）
   *
   * @param conditions a set of conditional expressions to build a {@code AndConditionSet}. // 用于构建 AndConditionSet 的条件表达式集合
   * @return a builder object // 返回构建器对象
   */
  public static BuildableAndConditionSet andConditionSet(Set<ConditionalExpression> conditions) { // 静态工厂方法，从条件集合直接创建 AndConditionSet 构建器
    return new BuildableAndConditionSet(ImmutableSet.copyOf(conditions)); // 创建 BuildableAndConditionSet 实例，使用不可变集合副本存储条件
  }

  /**
   * Returns a builder object to build a {@code OrConditionSet}. // 返回一个构建器对象，用于构建 OrConditionSet（或条件集）
   *
   * @param conditions a set of conditional expressions to build a {@code OrConditionSet}. // 用于构建 OrConditionSet 的条件表达式集合
   * @return a builder object // 返回构建器对象
   */
  public static BuildableOrConditionSet orConditionSet(Set<ConditionalExpression> conditions) { // 静态工厂方法，从条件集合直接创建 OrConditionSet 构建器
    return new BuildableOrConditionSet(ImmutableSet.copyOf(conditions)); // 创建 BuildableOrConditionSet 实例，使用不可变集合副本存储条件
  }

  @Immutable
  public static class AndOrConditionSetBuilder { // 与/或条件集构建器内部类，用于从单个条件开始构建 AndConditionSet 或 OrConditionSet，采用不可变设计确保线程安全

    private final ImmutableSet<ConditionalExpression> conditions; // 存储条件表达式的不可变集合，使用 final 确保引用不可变，线程安全

    private AndOrConditionSetBuilder(ImmutableSet<ConditionalExpression> conditions) { // 私有构造函数，初始化条件集合
      this.conditions = conditions; // 将传入的不可变条件集合赋值给成员变量
    }

    /**
     * Adds a conditional expression for a {@code AndConditionSet}. // 添加一个条件表达式到 AndConditionSet 中
     *
     * @param condition a conditional expression for a {@code AndConditionSet}. // 要添加到 AndConditionSet 的条件表达式
     * @return a builder object // 返回构建器对象
     */
    public BuildableAndConditionSet and(ConditionalExpression condition) { // 链式方法，添加一个条件并返回 AndConditionSet 构建器
      return new BuildableAndConditionSet( // 创建新的 BuildableAndConditionSet 实例
          new ImmutableSet.Builder<ConditionalExpression>() // 创建不可变集合构建器
              .addAll(conditions) // 添加原有所有条件
              .add(condition) // 添加新的条件
              .build()); // 构建新的不可变条件集合并返回
    }

    /**
     * Adds a conditional expression for a {@code OrConditionSet}. // 添加一个条件表达式到 OrConditionSet 中
     *
     * @param condition a conditional expression for a {@code OrConditionSet}. // 要添加到 OrConditionSet 的条件表达式
     * @return a builder object // 返回构建器对象
     */
    public BuildableOrConditionSet or(ConditionalExpression condition) { // 链式方法，添加一个条件并返回 OrConditionSet 构建器
      return new BuildableOrConditionSet( // 创建新的 BuildableOrConditionSet 实例
          new ImmutableSet.Builder<ConditionalExpression>() // 创建不可变集合构建器
              .addAll(conditions) // 添加原有所有条件
              .add(condition) // 添加新的条件
              .build()); // 构建新的不可变条件集合并返回
    }
  }

  @Immutable
  public static class BuildableAndConditionSet { // 可构建的与条件集内部类，专门用于构建 AndConditionSet，采用不可变设计确保线程安全

    private final ImmutableSet<ConditionalExpression> conditions; // 存储条件表达式的不可变集合，使用 final 确保引用不可变，线程安全

    BuildableAndConditionSet(ImmutableSet<ConditionalExpression> conditions) { // 包级私有构造函数，初始化条件集合
      this.conditions = conditions; // 将传入的不可变条件集合赋值给成员变量
    }

    /**
     * Adds a conditional expression for a {@code AndConditionSet}. // 添加一个条件表达式到 AndConditionSet 中
     *
     * @param condition a conditional expression for a {@code AndConditionSet}. // 要添加到 AndConditionSet 的条件表达式
     * @return a builder object // 返回构建器对象
     */
    public BuildableAndConditionSet and(ConditionalExpression condition) { // 链式方法，添加一个条件并返回当前构建器实例
      return new BuildableAndConditionSet( // 创建新的 BuildableAndConditionSet 实例
          new ImmutableSet.Builder<ConditionalExpression>() // 创建不可变集合构建器
              .addAll(conditions) // 添加原有所有条件
              .add(condition) // 添加新的条件
              .build()); // 构建新的不可变条件集合并返回
    }

    /**
     * Builds an and-wise condition set with the specified conditional expressions. // 使用指定的条件表达式构建一个与条件集
     *
     * @return an and-wise condition set // 返回构建好的 AndConditionSet 对象
     */
    public AndConditionSet build() { // 构建方法，创建最终的 AndConditionSet 对象
      return new AndConditionSet(conditions); // 使用存储的条件集合创建 AndConditionSet 实例并返回
    }
  }

  @Immutable
  public static class BuildableOrConditionSet { // 可构建的或条件集内部类，专门用于构建 OrConditionSet，采用不可变设计确保线程安全

    private final ImmutableSet<ConditionalExpression> conditions; // 存储条件表达式的不可变集合，使用 final 确保引用不可变，线程安全

    private BuildableOrConditionSet(ImmutableSet<ConditionalExpression> conditions) { // 私有构造函数，初始化条件集合
      this.conditions = conditions; // 将传入的不可变条件集合赋值给成员变量
    }

    /**
     * Adds a conditional expression for a {@code OrConditionSet}. // 添加一个条件表达式到 OrConditionSet 中
     *
     * @param condition a conditional expression for a {@code OrConditionSet}. // 要添加到 OrConditionSet 的条件表达式
     * @return a builder object // 返回构建器对象
     */
    public BuildableOrConditionSet or(ConditionalExpression condition) { // 链式方法，添加一个条件并返回当前构建器实例
      return new BuildableOrConditionSet( // 创建新的 BuildableOrConditionSet 实例
          new ImmutableSet.Builder<ConditionalExpression>() // 创建不可变集合构建器
              .addAll(conditions) // 添加原有所有条件
              .add(condition) // 添加新的条件
              .build()); // 构建新的不可变条件集合并返回
    }

    /**
     * Builds an or-wise condition set with the specified conditional expressions. // 使用指定的条件表达式构建一个或条件集
     *
     * @return an or-wise condition set // 返回构建好的 OrConditionSet 对象
     */
    public OrConditionSet build() { // 构建方法，创建最终的 OrConditionSet 对象
      return new OrConditionSet(conditions); // 使用存储的条件集合创建 OrConditionSet 实例并返回
    }
  }
}
