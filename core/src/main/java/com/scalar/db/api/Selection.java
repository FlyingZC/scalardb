package com.scalar.db.api;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * An abstraction for the selection operations such as {@link Get} and {@link Scan}.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public abstract class Selection extends Operation { // 抽象类，封装选择操作（如Get和Scan）的通用逻辑，继承自Operation基类，负责投影列管理和条件表达式处理，使用析取范式（DNF）表示复杂查询条件
  private final List<String> projections; // 投影列列表，存储需要返回的列名，用于限制查询结果返回的字段
  private final ImmutableSet<Conjunction> conjunctions; // 条件合取集合，使用析取范式（DNF）表示查询条件，每个Conjunction代表一组AND条件，多个Conjunction之间是OR关系

  Selection(
      @Nullable String namespace,
      String tableName,
      Key partitionKey,
      @Nullable Key clusteringKey,
      @Nullable Consistency consistency,
      ImmutableMap<String, String> attributes,
      List<String> projections,
      ImmutableSet<Conjunction> conjunctions) { // 全参数构造函数，初始化选择操作的所有属性，包括命名空间、表名、主键、一致性级别、属性、投影列和条件表达式
    super(namespace, tableName, partitionKey, clusteringKey, consistency, attributes); // 调用父类Operation构造函数，初始化基础操作属性
    this.projections = projections; // 初始化投影列列表
    this.conjunctions = conjunctions; // 初始化条件合取集合
  }

  /**
   * @param partitionKey a partition key
   * @param clusteringKey a clustering key
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Selection(Key partitionKey, Key clusteringKey) { // 已废弃的构造函数，仅使用分区键和聚类键初始化，自3.6.0版本起废弃，将在5.0.0版本移除
    super(partitionKey, clusteringKey); // 调用父类构造函数，仅初始化主键
    projections = new ArrayList<>(); // 初始化空的投影列列表
    conjunctions = ImmutableSet.of(); // 初始化空的条件合取集合
  }

  /**
   * @param selection a selection
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Selection(Selection selection) { // 已废弃的复制构造函数，从现有Selection对象创建副本，自3.6.0版本起废弃，将在5.0.0版本移除
    super(selection); // 调用父类构造函数，复制基础操作属性
    projections = new ArrayList<>(selection.projections); // 复制投影列列表，创建新的ArrayList实例
    conjunctions = selection.conjunctions; // 引用原对象的条件合取集合（ImmutableSet本身不可变，可安全共享）
  }

  /**
   * Appends the specified column name to the list of projections.
   *
   * @param projection a column name to project
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Selection withProjection(String projection) { // 已废弃的方法，向投影列列表添加单个列名，支持链式调用，自3.6.0版本起废弃，将在5.0.0版本移除
    projections.add(projection); // 将指定的列名添加到投影列列表末尾
    return this; // 返回当前对象，支持链式调用
  }

  /**
   * Appends the specified collection of the specified column names to the list of projections.
   *
   * @param projections a collection of the column names to project
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Selection withProjections(Collection<String> projections) { // 已废弃的方法，向投影列列表批量添加列名集合，支持链式调用，自3.6.0版本起废弃，将在5.0.0版本移除
    this.projections.addAll(projections); // 将集合中的所有列名添加到投影列列表
    return this; // 返回当前对象，支持链式调用
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0. */
  @Deprecated
  public void clearProjections() { // 已废弃的方法，清空投影列列表，自3.6.0版本起废弃，将在5.0.0版本移除
    projections.clear(); // 清空投影列列表中的所有列名
  }

  @Nonnull
  public List<String> getProjections() { // 获取投影列列表的不可变副本，防止外部修改内部状态
    return ImmutableList.copyOf(projections); // 返回投影列列表的不可变副本，确保封装性
  }

  /**
   * Returns the set of {@code Conjunction}. We regard this set as a disjunction of conjunctions
   * (i.e., a disjunctive normal form, DNF).
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @return set of {@code Conjunction}
   */
  @Nonnull
  public Set<Conjunction> getConjunctions() { // 获取条件合取集合，该集合表示析取范式（DNF），主要用于内部使用，可能引入破坏性变更，用户不应依赖此方法
    return conjunctions; // 返回条件合取集合的引用，由于ImmutableSet不可变，可安全返回
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Selection} and
   *   <li>both instances have the same projections
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，比较两个Selection对象是否相等，需要满足父类相等、类型相同、投影列和条件合取集合都相等
    if (!super.equals(o)) { // 首先调用父类equals方法，比较父类属性是否相等
      return false; // 父类属性不相等，返回false
    }
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 同一对象引用，直接返回true
    }
    if (!(o instanceof Selection)) { // 检查对象类型是否为Selection
      return false; // 类型不匹配，返回false
    }
    Selection other = (Selection) o; // 将对象强转为Selection类型
    return projections.equals(other.projections) && conjunctions.equals(other.conjunctions); // 比较投影列列表和条件合取集合是否都相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，与equals方法保持一致，基于父类hashCode、投影列列表和条件合取集合生成哈希值
    return Objects.hash(super.hashCode(), projections, conjunctions); // 使用Objects.hash方法组合父类hashCode、投影列和条件合取集合的哈希值
  }

  /**
   * A conjunctive set of {@link ConditionalExpression}, and it is an internal representation of the
   * optional parameter for {@link Selection} operations, which specifies arbitrary conditions with
   * a disjunction of {@link Conjunction}s (i.e., a disjunctive normal form, DNF). Its functionality
   * is similar to {@link AndConditionSet}, but unlike {@link AndConditionSet}, this class is
   * primarily used for an internal purpose. Breaking changes can and will be introduced to this
   * class. Users should not depend on it.
   */
  @Immutable
  public static class Conjunction { // 内部静态类，表示条件表达式的合取集合，用于析取范式（DNF）的内部表示，功能类似AndConditionSet但主要用于内部目的，可能引入破坏性变更，用户不应依赖
    private final ImmutableSet<ConditionalExpression> conditions; // 条件表达式集合，存储该合取中的所有条件，使用ImmutableSet确保不可变性

    private Conjunction(ImmutableSet<ConditionalExpression> conditions) { // 私有构造函数，使用条件表达式集合初始化Conjunction对象
      this.conditions = conditions; // 初始化条件表达式集合
    }

    /**
     * Returns the set of {@code ConditionalExpression} which this conjunction is composed of.
     *
     * @return set of {@code ConditionalExpression} which this conjunction is composed of
     */
    public Set<ConditionalExpression> getConditions() { // 获取构成该合取的条件表达式集合
      return conditions; // 返回条件表达式集合的引用，由于ImmutableSet不可变，可安全返回
    }

    /**
     * Creates a {@code Conjunction} object with a single conditional expression.
     *
     * @param condition a conditional expression
     * @return a {@code Conjunction} object
     */
    public static Conjunction of(ConditionalExpression condition) { // 静态工厂方法，使用单个条件表达式创建Conjunction对象
      return new Conjunction(ImmutableSet.of(condition)); // 创建包含单个条件的ImmutableSet，并构造Conjunction对象
    }

    /**
     * Creates a {@code Conjunction} object with a collection of conditional expressions.
     *
     * @param conditions a collection of conditional expressions
     * @return a {@code Conjunction} object
     */
    public static Conjunction of(Collection<ConditionalExpression> conditions) { // 静态工厂方法，使用条件表达式集合创建Conjunction对象
      return new Conjunction(ImmutableSet.copyOf(conditions)); // 从集合创建不可变的ImmutableSet，并构造Conjunction对象
    }

    /**
     * Creates a {@code Conjunction} object with conditional expressions.
     *
     * @param conditions conditional expressions
     * @return a {@code Conjunction} object
     */
    public static Conjunction of(ConditionalExpression... conditions) { // 静态工厂方法，使用可变参数的条件表达式创建Conjunction对象
      return new Conjunction(ImmutableSet.copyOf(conditions)); // 从可变参数数组创建不可变的ImmutableSet，并构造Conjunction对象
    }

    /**
     * Indicates whether some other object is "equal to" this object. The other object is considered
     * equal if:
     *
     * <ul>
     *   <li>it is also an {@code Conjunction}
     *   <li>both instances have the same set of {@code ConditionalExpression}
     * </ul>
     *
     * @param o an object to be tested for equality
     * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
     */
    @Override
    public boolean equals(Object o) { // 重写equals方法，比较两个Conjunction对象是否相等，需要满足类型相同和条件表达式集合相等
      if (o == this) { // 检查是否是同一个对象引用
        return true; // 同一对象引用，直接返回true
      }
      if (!(o instanceof Conjunction)) { // 检查对象类型是否为Conjunction
        return false; // 类型不匹配，返回false
      }
      Conjunction other = (Conjunction) o; // 将对象强转为Conjunction类型
      return conditions.equals(other.conditions); // 比较条件表达式集合是否相等
    }

    @Override
    public int hashCode() { // 重写hashCode方法，与equals方法保持一致，基于条件表达式集合生成哈希值
      return Objects.hash(conditions); // 使用Objects.hash方法基于条件表达式集合生成哈希值
    }

    @Override
    public String toString() { // 重写toString方法，返回条件表达式集合的字符串表示
      return conditions.toString(); // 返回条件表达式集合的字符串表示
    }
  }
}
