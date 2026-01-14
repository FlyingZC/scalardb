package com.scalar.db.storage.cosmos;

import static com.scalar.db.storage.cosmos.CosmosUtils.quoteKeyword;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.MutationConditionVisitor;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.UpdateIf;
import com.scalar.db.api.UpdateIfExists;
import java.util.function.Consumer;
import javax.annotation.concurrent.NotThreadSafe;
import org.jooq.Field;
import org.jooq.SelectConditionStep;
import org.jooq.conf.ParamType;
import org.jooq.impl.DSL;

/**
 * A builder to make a query statement for a stored procedure of Cosmos DB from conditions // 为Cosmos DB存储过程构建查询语句的构建器，用于处理条件表达式
 *
 * @author Yuji Ito
 */
@NotThreadSafe // 标记此类非线程安全，不支持并发访问
public class ConditionalQueryBuilder implements MutationConditionVisitor { // 条件查询构建器，实现MutationConditionVisitor接口以访问各种条件类型
  private final SelectConditionStep<org.jooq.Record> select; // JOOQ的SelectConditionStep对象，用于构建带条件的SELECT查询语句
  private final ValueBinder binder; // 值绑定器，用于将条件表达式的值绑定到查询参数中

  public ConditionalQueryBuilder(SelectConditionStep<org.jooq.Record> select) { // 构造函数，接收SelectConditionStep对象初始化查询构建器
    this.select = select; // 保存传入的SelectConditionStep对象到成员变量
    binder = new ValueBinder(); // 创建ValueBinder实例用于值绑定
  }

  public String getQuery() { // 获取构建好的查询语句字符串
    return select.getSQL(ParamType.INLINED); // 返回将参数内联后的SQL查询字符串
  }

  /**
   * Adds {@code PutIf}-specific conditions to the query // 将PutIf特定的条件添加到查询中
   *
   * @param condition {@code PutIf} condition // PutIf条件对象，包含需要满足的条件表达式
   */
  @Override
  public void visit(PutIf condition) { // 访问PutIf条件，处理Put操作的条件表达式
    condition
        .getExpressions() // 获取条件表达式列表
        .forEach( // 遍历每个条件表达式
            e -> { // 对每个表达式进行处理
              binder.set(createConditionWith(e)); // 设置binder的条件处理逻辑，根据操作符创建相应的条件Consumer
              e.getColumn().accept(binder); // 让列接受binder的访问，触发值绑定和条件添加
            });
  }

  /**
   * Adds {@code PutIfExists}-specific conditions to the query // 将PutIfExists特定的条件添加到查询中
   *
   * @param condition {@code PutIfExists} condition // PutIfExists条件对象
   */
  @Override
  public void visit(PutIfExists condition) { // 访问PutIfExists条件
    // nothing to do // 无需额外处理，PutIfExists由存储过程逻辑处理
  }

  /**
   * Adds {@code PutIfNotExists}-specific conditions to the query // 将PutIfNotExists特定的条件添加到查询中
   *
   * @param condition {@code PutIfNotExists} condition // PutIfNotExists条件对象
   */
  @Override
  public void visit(PutIfNotExists condition) { // 访问PutIfNotExists条件
    // nothing to do // 无需额外处理，PutIfNotExists由存储过程逻辑处理
  }

  /**
   * Adds {@code DeleteIf}-specific conditions to the query // 将DeleteIf特定的条件添加到查询中
   *
   * @param condition {@code DeleteIf} condition // DeleteIf条件对象，包含需要满足的条件表达式
   */
  @Override
  public void visit(DeleteIf condition) { // 访问DeleteIf条件，处理Delete操作的条件表达式
    condition
        .getExpressions() // 获取条件表达式列表
        .forEach( // 遍历每个条件表达式
            e -> { // 对每个表达式进行处理
              binder.set(createConditionWith(e)); // 设置binder的条件处理逻辑，根据操作符创建相应的条件Consumer
              e.getColumn().accept(binder); // 让列接受binder的访问，触发值绑定和条件添加
            });
  }

  /**
   * Adds {@code DeleteIfExists}-specific conditions to the query // 将DeleteIfExists特定的条件添加到查询中
   *
   * @param condition {@code DeleteIfExists} condition // DeleteIfExists条件对象
   */
  @Override
  public void visit(DeleteIfExists condition) { // 访问DeleteIfExists条件
    // nothing to do // 无需额外处理，DeleteIfExists由存储过程逻辑处理
  }

  private <T> Consumer<T> createConditionWith(ConditionalExpression e) { // 根据条件表达式创建相应的条件Consumer，用于将条件添加到SELECT查询中
    Field<Object> field = DSL.field("r.values" + quoteKeyword(e.getColumn().getName())); // 创建JOQ字段对象，引用Cosmos DB记录中的values数组中的指定列
    switch (e.getOperator()) { // 根据条件操作符类型进行分支处理
      case EQ: // 等于操作符
        return v -> select.and(field.equal(v)); // 返回一个Consumer，将等于条件添加到查询中
      case NE: // 不等于操作符
        return v -> select.and(field.notEqual(v)); // 返回一个Consumer，将不等于条件添加到查询中
      case GT: // 大于操作符
        return v -> select.and(field.greaterThan(v)); // 返回一个Consumer，将大于条件添加到查询中
      case GTE: // 大于等于操作符
        return v -> select.and(field.greaterOrEqual(v)); // 返回一个Consumer，将大于等于条件添加到查询中
      case LT: // 小于操作符
        return v -> select.and(field.lessThan(v)); // 返回一个Consumer，将小于条件添加到查询中
      case LTE: // 小于等于操作符
        return v -> select.and(field.lessOrEqual(v)); // 返回一个Consumer，将小于等于条件添加到查询中
      case IS_NULL: // IS NULL操作符
        return v -> select.and("NOT IS_DEFINED(" + field.getName() + ")"); // 返回一个Consumer，将NOT IS_DEFINED条件添加到查询中，用于检查字段未定义
      case IS_NOT_NULL: // IS NOT NULL操作符
        return v -> select.and("IS_DEFINED(" + field.getName() + ")"); // 返回一个Consumer，将IS_DEFINED条件添加到查询中，用于检查字段已定义
      default: // 其他不支持的操作符
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的操作符
    }
  }

  @Override
  public void visit(UpdateIf condition) { // 访问UpdateIf条件
    throw new AssertionError("UpdateIf is not supported"); // 抛出断言错误，Cosmos DB不支持UpdateIf条件
  }

  @Override
  public void visit(UpdateIfExists condition) { // 访问UpdateIfExists条件
    throw new AssertionError("UpdateIfExists is not supported"); // 抛出断言错误，Cosmos DB不支持UpdateIfExists条件
  }
}