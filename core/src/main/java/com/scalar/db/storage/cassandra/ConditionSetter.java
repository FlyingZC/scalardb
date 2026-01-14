package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;
import static com.datastax.driver.core.querybuilder.QueryBuilder.bindMarker;
import static com.datastax.driver.core.querybuilder.QueryBuilder.eq;
import static com.datastax.driver.core.querybuilder.QueryBuilder.gt;
import static com.datastax.driver.core.querybuilder.QueryBuilder.gte;
import static com.datastax.driver.core.querybuilder.QueryBuilder.lt;
import static com.datastax.driver.core.querybuilder.QueryBuilder.lte;
import static com.datastax.driver.core.querybuilder.QueryBuilder.ne;

import com.datastax.driver.core.querybuilder.BuiltStatement;
import com.datastax.driver.core.querybuilder.Clause;
import com.datastax.driver.core.querybuilder.Delete;
import com.datastax.driver.core.querybuilder.Insert;
import com.datastax.driver.core.querybuilder.Update;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.MutationConditionVisitor;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.UpdateIf;
import com.scalar.db.api.UpdateIfExists;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A visitor class to configure condition-specific statement // 这是一个访问者类，用于配置特定条件的Cassandra语句，实现了访问者模式来处理不同类型的条件
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe // 标记该类不是线程安全的，不能在多线程环境中共享实例
public class ConditionSetter implements MutationConditionVisitor { // 条件设置器类，实现了MutationConditionVisitor接口，用于访问不同类型的条件并设置到Cassandra语句中
  private final BuiltStatement statement; // Cassandra构建语句对象，存储需要设置条件的语句（如Insert、Update、Delete）

  /**
   * Constructs {@code ConditionSetter} with the specified {@code BuiltStatement} // 构造函数，使用指定的Cassandra构建语句创建ConditionSetter实例
   *
   * @param statement {@code BuiltStatement} to set conditions // 需要设置条件的Cassandra构建语句对象
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变的外部对象引用
  public ConditionSetter(BuiltStatement statement) { // 构造函数，初始化ConditionSetter实例
    this.statement = statement; // 将传入的Cassandra构建语句赋值给成员变量
  }

  /**
   * Adds {@code PutIf}-specific conditions to the statement // 向语句中添加PutIf特定的条件，用于在Put操作时满足指定条件才执行
   *
   * @param condition {@code PutIf} condition // PutIf条件对象，包含需要满足的条件表达式列表
   */
  @Override
  public void visit(PutIf condition) { // 访问PutIf条件，将条件设置到Update语句中
    Update.Where update = (Update.Where) statement; // 将语句转换为Update.Where类型，用于设置WHERE条件

    List<ConditionalExpression> expressions = condition.getExpressions(); // 获取PutIf条件中的所有条件表达式列表
    Update.Conditions cond = update.onlyIf(createClauseWith(expressions.get(0))); // 使用第一个条件表达式创建WHERE子句，并添加到Update语句中
    IntStream.range(1, expressions.size()) // 创建从1到表达式列表大小的整数流，用于处理剩余的条件表达式
        .forEach(i -> cond.and(createClauseWith(expressions.get(i)))); // 遍历剩余的条件表达式，使用AND逻辑连接到WHERE子句中
  }

  /**
   * Adds {@code PutIfExists}-specific conditions to the statement // 向语句中添加PutIfExists特定的条件，用于在Put操作时仅当记录已存在才执行
   *
   * @param condition {@code PutIfExists} condition // PutIfExists条件对象
   */
  @Override
  public void visit(PutIfExists condition) { // 访问PutIfExists条件，将条件设置到Update语句中
    Update.Where update = (Update.Where) statement; // 将语句转换为Update.Where类型
    update.ifExists(); // 设置Cassandra的IF EXISTS条件，确保仅当记录存在时才执行更新
  }

  /**
   * Adds {@code PutIfNotExists}-specific conditions to the statement // 向语句中添加PutIfNotExists特定的条件，用于在Put操作时仅当记录不存在才执行
   *
   * @param condition {@code PutIfNotExists} condition // PutIfNotExists条件对象
   */
  @Override
  public void visit(PutIfNotExists condition) { // 访问PutIfNotExists条件，将条件设置到Insert语句中
    Insert insert = (Insert) statement; // 将语句转换为Insert类型
    insert.ifNotExists(); // 设置Cassandra的IF NOT EXISTS条件，确保仅当记录不存在时才执行插入
  }

  /**
   * Adds {@code DeleteIf}-specific conditions to the statement // 向语句中添加DeleteIf特定的条件，用于在Delete操作时满足指定条件才执行
   *
   * @param condition {@code DeleteIf} condition // DeleteIf条件对象，包含需要满足的条件表达式列表
   */
  @Override
  public void visit(DeleteIf condition) { // 访问DeleteIf条件，将条件设置到Delete语句中
    Delete.Where delete = (Delete.Where) statement; // 将语句转换为Delete.Where类型，用于设置WHERE条件

    List<ConditionalExpression> expressions = condition.getExpressions(); // 获取DeleteIf条件中的所有条件表达式列表
    Delete.Conditions cond = delete.onlyIf(createClauseWith(expressions.get(0))); // 使用第一个条件表达式创建WHERE子句，并添加到Delete语句中
    IntStream.range(1, expressions.size()) // 创建从1到表达式列表大小的整数流，用于处理剩余的条件表达式
        .forEach(i -> cond.and(createClauseWith(expressions.get(i)))); // 遍历剩余的条件表达式，使用AND逻辑连接到WHERE子句中
  }

  /**
   * Adds {@code DeleteIfExists}-specific conditions to the statement // 向语句中添加DeleteIfExists特定的条件，用于在Delete操作时仅当记录存在才执行
   *
   * @param condition {@code DeleteIfExists} condition // DeleteIfExists条件对象
   */
  @Override
  public void visit(DeleteIfExists condition) { // 访问DeleteIfExists条件，将条件设置到Delete语句中
    Delete.Where delete = (Delete.Where) statement; // 将语句转换为Delete.Where类型
    delete.ifExists(); // 设置Cassandra的IF EXISTS条件，确保仅当记录存在时才执行删除
  }

  private Clause createClauseWith(ConditionalExpression e) { // 根据条件表达式创建Cassandra的WHERE子句，将ScalarDB的条件操作符转换为Cassandra的查询条件
    String name = quoteIfNecessary(e.getColumn().getName()); // 获取列名并使用引号包裹（如果需要），确保列名在Cassandra中正确识别
    switch (e.getOperator()) { // 根据条件操作符类型进行分支处理
      case EQ: // 等于操作符
      case IS_NULL: // IS NULL操作符
        return eq(name, bindMarker()); // 创建等于条件的WHERE子句，使用绑定标记作为值占位符
      case NE: // 不等于操作符
      case IS_NOT_NULL: // IS NOT NULL操作符
        return ne(name, bindMarker()); // 创建不等于条件的WHERE子句，使用绑定标记作为值占位符
      case GT: // 大于操作符
        return gt(name, bindMarker()); // 创建大于条件的WHERE子句，使用绑定标记作为值占位符
      case GTE: // 大于等于操作符
        return gte(name, bindMarker()); // 创建大于等于条件的WHERE子句，使用绑定标记作为值占位符
      case LT: // 小于操作符
        return lt(name, bindMarker()); // 创建小于条件的WHERE子句，使用绑定标记作为值占位符
      case LTE: // 小于等于操作符
        return lte(name, bindMarker()); // 创建小于等于条件的WHERE子句，使用绑定标记作为值占位符
      default: // 未知操作符
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的操作符类型
    }
  }

  @Override
  public void visit(UpdateIf condition) { // 访问UpdateIf条件，Cassandra存储不支持此操作
    throw new AssertionError("UpdateIf is not supported"); // 抛出断言错误，提示UpdateIf操作不被支持
  }

  @Override
  public void visit(UpdateIfExists condition) { // 访问UpdateIfExists条件，Cassandra存储不支持此操作
    throw new AssertionError("UpdateIfExists is not supported"); // 抛出断言错误，提示UpdateIfExists操作不被支持
  }
}