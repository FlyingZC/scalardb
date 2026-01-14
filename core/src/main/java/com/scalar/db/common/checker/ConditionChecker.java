package com.scalar.db.common.checker;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.MutationConditionVisitor;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.UpdateIf;
import com.scalar.db.api.UpdateIfExists;
import java.util.List;
import javax.annotation.concurrent.NotThreadSafe;

/** A checker for the conditions of mutations for the storage abstraction. */
@NotThreadSafe
public class ConditionChecker implements MutationConditionVisitor { // 变更条件检查器，用于验证存储抽象层的变更操作条件是否合法，采用访问者模式遍历不同类型的条件表达式
  private final TableMetadata tableMetadata; // 表元数据，用于获取表的列定义信息以验证条件表达式中的列是否合法
  private boolean isPut; // 标识当前操作是否为Put操作，用于区分Put和Delete操作的条件验证逻辑
  private boolean isValid; // 标识条件检查结果，true表示条件合法，false表示条件不合法

  public ConditionChecker(TableMetadata tableMetadata) { // 构造函数，初始化条件检查器并传入表元数据
    this.tableMetadata = tableMetadata; // 保存表元数据引用，用于后续的条件表达式列验证
  }

  public boolean check(MutationCondition condition, boolean isPut) { // 执行条件检查的主入口方法，接收变更条件和操作类型标识
    this.isPut = isPut; // 设置当前操作类型标识，区分Put和Delete操作
    condition.accept(this); // 使用访问者模式，让条件对象调用自身的visit方法，根据条件类型分发到对应的处理逻辑
    return isValid; // 返回条件检查结果，true表示条件合法，false表示条件不合法
  }

  @Override
  public void visit(PutIf condition) { // 访问PutIf条件，处理Put操作的条件表达式验证
    if (!isPut) { // 检查当前操作是否为Put操作
      isValid = false; // 如果不是Put操作，则条件不合法，因为PutIf条件只能用于Put操作
      return; // 直接返回，无需继续检查
    }

    checkExpressions(condition.getExpressions()); // 如果是Put操作，则调用checkExpressions方法验证条件表达式列表中的每个表达式
  }

  @Override
  public void visit(PutIfExists condition) { // 访问PutIfExists条件，处理Put操作的存在性条件验证
    isValid = isPut; // 条件合法性取决于当前操作是否为Put操作，PutIfExists只能用于Put操作
  }

  @Override
  public void visit(PutIfNotExists condition) { // 访问PutIfNotExists条件，处理Put操作的非存在性条件验证
    isValid = isPut; // 条件合法性取决于当前操作是否为Put操作，PutIfNotExists只能用于Put操作
  }

  @Override
  public void visit(DeleteIf condition) { // 访问DeleteIf条件，处理Delete操作的条件表达式验证
    if (isPut) { // 检查当前操作是否为Put操作
      isValid = false; // 如果是Put操作，则条件不合法，因为DeleteIf条件只能用于Delete操作
      return; // 直接返回，无需继续检查
    }

    checkExpressions(condition.getExpressions()); // 如果是Delete操作，则调用checkExpressions方法验证条件表达式列表中的每个表达式
  }

  @Override
  public void visit(DeleteIfExists condition) { // 访问DeleteIfExists条件，处理Delete操作的存在性条件验证
    isValid = !isPut; // 条件合法性取决于当前操作是否为Delete操作，DeleteIfExists只能用于Delete操作
  }

  private void checkExpressions(List<ConditionalExpression> expressions) { // 验证条件表达式列表中的每个表达式是否合法
    for (ConditionalExpression expression : expressions) { // 遍历条件表达式列表
      if (expression.getOperator() == Operator.IS_NULL // 检查操作符是否为IS_NULL
          || expression.getOperator() == Operator.IS_NOT_NULL) { // 或操作符是否为IS_NOT_NULL
        // the value must be null if the operator is 'is null' or `is not null` // 如果操作符是IS_NULL或IS_NOT_NULL，则值必须为null
        isValid = // 验证列是否合法，使用ColumnChecker检查列是否存在、是否允许null值等，此时允许值为null
            new ColumnChecker(tableMetadata, false, true, false, true) // 创建ColumnChecker实例，参数分别表示：表元数据、不允许非null值、允许null值、不检查分区键、检查列存在性
                .check(expression.getColumn()); // 检查条件表达式中的列名是否合法
      } else { // 如果操作符不是IS_NULL或IS_NOT_NULL
        // Otherwise, the value must not be null // 否则，值不能为null
        isValid = // 验证列是否合法，使用ColumnChecker检查列是否存在、是否允许非null值等，此时不允许值为null
            new ColumnChecker(tableMetadata, true, false, false, true) // 创建ColumnChecker实例，参数分别表示：表元数据、允许非null值、不允许null值、不检查分区键、检查列存在性
                .check(expression.getColumn()); // 检查条件表达式中的列名是否合法
      }
      if (!isValid) { // 如果验证结果为false，表示条件表达式不合法
        break; // 立即终止循环，无需继续检查剩余的表达式
      }
    }
  }

  @Override
  public void visit(UpdateIf condition) { // 访问UpdateIf条件，处理Update操作的条件表达式验证
    isValid = false; // ConditionChecker不支持Update操作的条件验证，直接返回false
  }

  @Override
  public void visit(UpdateIfExists condition) { // 访问UpdateIfExists条件，处理Update操作的存在性条件验证
    isValid = false; // ConditionChecker不支持Update操作的条件验证，直接返回false
  }
}