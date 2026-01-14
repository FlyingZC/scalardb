package com.scalar.db.util;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan.Ordering;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.Assertions;

public final class TestUtils { // 测试工具类，为集成测试提供各种测试数据生成和断言辅助方法，支持随机值生成、极值生成、结果比较等功能

  public static final int MAX_TEXT_COUNT = 20; // TEXT类型列的最大字符数常量，用于生成随机TEXT值时的长度上限
  public static final int MAX_BLOB_LENGTH = 20; // BLOB类型列的最大字节数常量，用于生成随机BLOB值时的长度上限

  private TestUtils() {} // 私有构造函数，防止实例化该工具类

  public static Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象，根据指定的数据类型生成相应类型的随机列，不允许空值
      Random random, String columnName, DataType dataType) {
    return getColumnWithRandomValue(random, columnName, dataType, false); // 调用重载方法，allowEmpty参数设为false表示不允许生成空值
  }

  public static Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象，根据指定的数据类型生成相应类型的随机列，可控制是否允许空值
      Random random, String columnName, DataType dataType, boolean allowEmpty) {
    switch (dataType) { // 根据数据类型选择生成对应的随机列
      case BOOLEAN:
        return BooleanColumn.of(columnName, random.nextBoolean()); // 生成布尔类型的随机列，值为true或false
      case INT:
        return IntColumn.of(columnName, random.nextInt()); // 生成整数类型的随机列，值为任意int范围内的随机数
      case BIGINT:
        return BigIntColumn.of(columnName, nextBigInt(random)); // 生成长整数类型的随机列，值为BigIntColumn范围内的随机数
      case FLOAT:
        return FloatColumn.of(columnName, nextFloat(random)); // 生成浮点数类型的随机列，值为Float范围内的随机数
      case DOUBLE:
        return DoubleColumn.of(columnName, nextDouble(random)); // 生成双精度浮点数类型的随机列，值为Double范围内的随机数
      case TEXT:
        int count = // 计算随机字符串的长度，如果允许空值则可能为0，否则至少为1
            allowEmpty ? random.nextInt(MAX_TEXT_COUNT) : random.nextInt(MAX_TEXT_COUNT - 1) + 1;
        return TextColumn.of( // 生成文本类型的随机列，值为指定长度的随机字符串
            columnName, RandomStringUtils.random(count, 0, 0, true, true, null, random)); // 使用随机字符生成器创建字符串
      case BLOB:
        int length = // 计算随机字节数组的长度，如果允许空值则可能为0，否则至少为1
            allowEmpty ? random.nextInt(MAX_BLOB_LENGTH) : random.nextInt(MAX_BLOB_LENGTH - 1) + 1;
        byte[] bytes = new byte[length]; // 创建指定长度的字节数组
        random.nextBytes(bytes); // 用随机字节填充字节数组
        return BlobColumn.of(columnName, bytes); // 生成二进制大对象类型的随机列，值为随机字节数组
      case DATE:
        return DateColumn.of(columnName, nextDate(random)); // 生成日期类型的随机列，值为DateColumn范围内的随机日期
      case TIME:
        return TimeColumn.of(columnName, nextTime(random)); // 生成时间类型的随机列，值为TimeColumn范围内的随机时间
      case TIMESTAMP:
        return TimestampColumn.of(columnName, nextTimestamp(random)); // 生成时间戳类型的随机列，值为TimestampColumn范围内的随机时间戳
      case TIMESTAMPTZ:
        return TimestampTZColumn.of(columnName, nextTimestampTZ(random)); // 生成带时区时间戳类型的随机列，值为TimestampTZColumn范围内的随机带时区时间戳
      default:
        throw new AssertionError(); // 遇到未知数据类型时抛出断言错误
    }
  }

  public static long nextBigInt(Random random) { // 生成BigIntColumn范围内的随机长整数
    return random // 使用Random的longs方法生成指定范围内的随机数
        .longs(1, BigIntColumn.MIN_VALUE, (BigIntColumn.MAX_VALUE + 1)) // 生成1个在BigIntColumn最小值到最大值之间的随机长整数
        .findFirst() // 获取流中的第一个元素
        .orElse(0); // 如果流为空则返回0
  }

  public static float nextFloat(Random random) { // 生成Float范围内的随机浮点数
    return (float) random.doubles(1, Float.MIN_VALUE, Float.MAX_VALUE).findFirst().orElse(0.0d); // 使用Random的doubles方法生成随机数并转换为float类型
  }

  public static double nextDouble(Random random) { // 生成Double范围内的随机双精度浮点数
    return random.doubles(1, Double.MIN_VALUE, Double.MAX_VALUE).findFirst().orElse(0.0d); // 使用Random的doubles方法生成指定范围内的随机双精度数
  }

  public static LocalDate nextDate(Random random) { // 生成DateColumn范围内的随机日期
    return nextLocalDate( // 调用内部方法生成随机本地日期
        random, DateColumn.MIN_VALUE.toEpochDay(), DateColumn.MAX_VALUE.toEpochDay()); // 使用DateColumn的最小值和最大值的纪元日作为范围
  }

  public static LocalTime nextTime(Random random) { // 生成TimeColumn范围内的随机时间
    return nextLocalTime( // 调用内部方法生成随机本地时间
        random,
        TimeColumn.MIN_VALUE.toNanoOfDay(), // 使用TimeColumn最小值的纳秒数作为下限
        TimeColumn.MAX_VALUE.toNanoOfDay(), // 使用TimeColumn最大值的纳秒数作为上限
        TimeColumn.FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS); // 使用TimeColumn的纳秒级精度作为分辨率
  }

  public static LocalDateTime nextTimestamp(Random random) { // 生成TimestampColumn范围内的随机时间戳
    LocalDate date = // 生成随机日期部分
        nextLocalDate(
            random,
            TimestampColumn.MIN_VALUE.getLong(ChronoField.EPOCH_DAY), // 使用TimestampColumn最小值的纪元日作为下限
            TimestampColumn.MAX_VALUE.getLong(ChronoField.EPOCH_DAY)); // 使用TimestampColumn最大值的纪元日作为上限
    LocalTime time = // 生成随机时间部分
        nextLocalTime(
            random,
            TimestampColumn.MIN_VALUE.getLong(ChronoField.NANO_OF_DAY), // 使用TimestampColumn最小值的纳秒数作为下限
            TimestampColumn.MAX_VALUE.getLong(ChronoField.NANO_OF_DAY), // 使用TimestampColumn最大值的纳秒数作为上限
            TimestampColumn.FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS); // 使用TimestampColumn的纳秒级精度作为分辨率

    return LocalDateTime.of(date, time); // 将日期和时间组合成本地时间戳并返回
  }

  public static Instant nextTimestampTZ(Random random) { // 生成TimestampTZColumn范围内的随机带时区时间戳
    LocalDate date = // 生成随机日期部分
        nextLocalDate(
            random,
            TimestampTZColumn.MIN_VALUE.atOffset(ZoneOffset.UTC).getLong(ChronoField.EPOCH_DAY), // 使用TimestampTZColumn最小值在UTC时区的纪元日作为下限
            TimestampTZColumn.MAX_VALUE.atOffset(ZoneOffset.UTC).getLong(ChronoField.EPOCH_DAY)); // 使用TimestampTZColumn最大值在UTC时区的纪元日作为上限
    LocalTime time = // 生成随机时间部分
        nextLocalTime(
            random,
            TimestampTZColumn.MIN_VALUE.atOffset(ZoneOffset.UTC).getLong(ChronoField.NANO_OF_DAY), // 使用TimestampTZColumn最小值在UTC时区的纳秒数作为下限
            TimestampTZColumn.MAX_VALUE.atOffset(ZoneOffset.UTC).getLong(ChronoField.NANO_OF_DAY), // 使用TimestampTZColumn最大值在UTC时区的纳秒数作为上限
            TimestampTZColumn.FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS); // 使用TimestampTZColumn的纳秒级精度作为分辨率

    return LocalDateTime.of(date, time).toInstant(ZoneOffset.UTC); // 将日期和时间组合成本地时间戳，然后转换为UTC时区的Instant并返回
  }

  private static LocalDate nextLocalDate(Random random, long minEpochDay, long maxEpochDay) { // 生成指定纪元日范围内的随机本地日期
    long epochDay = random.longs(1, minEpochDay, maxEpochDay + 1).findFirst().orElse(0); // 在指定纪元日范围内生成随机纪元日
    return LocalDate.ofEpochDay(epochDay); // 将纪元日转换为LocalDate对象并返回
  }

  @SuppressWarnings("JavaLocalTimeGetNano") // 抑制FindBugs对getNano()方法的警告
  public static LocalTime nextLocalTime( // 生成指定纳秒数范围内的随机本地时间
      Random random, long minNanoOfDay, long maxNanoOfDay, int resolutionInNanos) {
    long nanoOfDay = random.longs(1, minNanoOfDay, maxNanoOfDay + 1).findFirst().orElse(0); // 在指定纳秒数范围内生成随机纳秒数
    LocalTime time = LocalTime.ofNanoOfDay(nanoOfDay); // 将纳秒数转换为LocalTime对象

    return time.withNano(time.getNano() / resolutionInNanos * resolutionInNanos); // 将纳秒部分对齐到指定的分辨率，确保精度符合要求
  }

  public static Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 生成具有最小值的列对象，不允许空值
    return getColumnWithMinValue(columnName, dataType, false); // 调用重载方法，allowEmpty参数设为false表示不允许空值
  }

  public static Column<?> getColumnWithMinValue( // 生成具有最小值的列对象，可控制是否允许空值
      String columnName, DataType dataType, boolean allowEmpty) {
    switch (dataType) { // 根据数据类型选择生成对应的最小值列
      case BIGINT:
        return BigIntColumn.of(columnName, BigIntColumn.MIN_VALUE); // 生成长整数类型的最小值列
      case INT:
        return IntColumn.of(columnName, Integer.MIN_VALUE); // 生成整数类型的最小值列
      case FLOAT:
        return FloatColumn.of(columnName, Float.MIN_VALUE); // 生成浮点数类型的最小值列
      case DOUBLE:
        return DoubleColumn.of(columnName, Double.MIN_VALUE); // 生成双精度浮点数类型的最小值列
      case BLOB:
        return BlobColumn.of(columnName, allowEmpty ? new byte[0] : new byte[] {0x00}); // 生成二进制大对象类型的最小值列，允许空值则为空数组，否则为包含最小字节的数组
      case TEXT:
        return TextColumn.of(columnName, allowEmpty ? "" : "\u0001"); // 生成文本类型的最小值列，允许空值则为空字符串，否则为最小字符
      case BOOLEAN:
        return BooleanColumn.of(columnName, false); // 生成布尔类型的最小值列，值为false
      case DATE:
        return DateColumn.of(columnName, DateColumn.MIN_VALUE); // 生成日期类型的最小值列
      case TIME:
        return TimeColumn.of(columnName, TimeColumn.MIN_VALUE); // 生成时间类型的最小值列
      case TIMESTAMP:
        return TimestampColumn.of(columnName, TimestampColumn.MIN_VALUE); // 生成时间戳类型的最小值列
      case TIMESTAMPTZ:
        return TimestampTZColumn.of(columnName, TimestampTZColumn.MIN_VALUE); // 生成带时区时间戳类型的最小值列
      default:
        throw new AssertionError(); // 遇到未知数据类型时抛出断言错误
    }
  }

  public static Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 生成具有最大值的列对象
    switch (dataType) { // 根据数据类型选择生成对应的最大值列
      case BIGINT:
        return BigIntColumn.of(columnName, BigIntColumn.MAX_VALUE); // 生成长整数类型的最大值列
      case INT:
        return IntColumn.of(columnName, Integer.MAX_VALUE); // 生成整数类型的最大值列
      case FLOAT:
        return FloatColumn.of(columnName, Float.MAX_VALUE); // 生成浮点数类型的最大值列
      case DOUBLE:
        return DoubleColumn.of(columnName, Double.MAX_VALUE); // 生成双精度浮点数类型的最大值列
      case BLOB:
        byte[] blobBytes = new byte[MAX_BLOB_LENGTH]; // 创建最大长度的字节数组
        Arrays.fill(blobBytes, (byte) 0xff); // 用最大字节值0xff填充数组
        return BlobColumn.of(columnName, blobBytes); // 生成二进制大对象类型的最大值列
      case TEXT:
        StringBuilder builder = new StringBuilder(); // 创建字符串构建器
        IntStream.range(0, MAX_TEXT_COUNT).forEach(i -> builder.append(Character.MAX_VALUE)); // 循环添加最大字符，构建最大长度的字符串
        return TextColumn.of(columnName, builder.toString()); // 生成文本类型的最大值列
      case BOOLEAN:
        return BooleanColumn.of(columnName, true); // 生成布尔类型的最大值列，值为true
      case DATE:
        return DateColumn.of(columnName, DateColumn.MAX_VALUE); // 生成日期类型的最大值列
      case TIME:
        return TimeColumn.of(columnName, TimeColumn.MAX_VALUE); // 生成时间类型的最大值列
      case TIMESTAMP:
        return TimestampColumn.of(columnName, TimestampColumn.MAX_VALUE); // 生成时间戳类型的最大值列
      case TIMESTAMPTZ:
        return TimestampTZColumn.of(columnName, TimestampTZColumn.MAX_VALUE); // 生成带时区时间戳类型的最大值列
      default:
        throw new AssertionError(); // 遇到未知数据类型时抛出断言错误
    }
  }

  public static List<BooleanColumn> booleanColumns(String columnName) { // 生成包含布尔类型两个可能值（false和true）的列列表
    return Arrays.asList(BooleanColumn.of(columnName, false), BooleanColumn.of(columnName, true)); // 返回包含false和true两个布尔列的列表
  }

  public static Order reverseOrder(Order order) { // 反转排序顺序，将升序转为降序，降序转为升序
    switch (order) { // 根据当前排序顺序进行反转
      case ASC:
        return Order.DESC; // 升序转为降序
      case DESC:
        return Order.ASC; // 降序转为升序
      default:
        throw new AssertionError(); // 遇到未知排序顺序时抛出断言错误
    }
  }

  public static Ordering getOrdering(String columnName, Order order) { // 根据列名和排序顺序创建Ordering对象
    switch (order) { // 根据排序顺序类型创建相应的Ordering
      case ASC:
        return Ordering.asc(columnName); // 创建升序Ordering对象
      case DESC:
        return Ordering.desc(columnName); // 创建降序Ordering对象
      default:
        throw new AssertionError(); // 遇到未知排序顺序时抛出断言错误
    }
  }

  /**
   * Find and return an expected result that matches the result
   *
   * @param result a result
   * @param expectedResults a list of expected results
   * @return the first {@link ExpectedResult} that matches the {@link Result}, otherwise return null
   */
  private static ExpectedResult findFirstMatchingResult( // 在预期结果列表中查找第一个与给定结果匹配的预期结果
      Result result, List<ExpectedResult> expectedResults) {
    for (ExpectedResult er : expectedResults) { // 遍历预期结果列表
      if (er.equalsResult(result)) { // 检查当前预期结果是否与给定结果相等
        return er; // 找到匹配的预期结果，立即返回
      }
    }
    return null; // 遍历完仍未找到匹配的预期结果，返回null
  }

  /**
   * Asserts the actualResults and expectedResults lists elements are equals without taking the list
   * order into consideration
   *
   * @param actualResults a list of results
   * @param expectedResults a list of expected results
   */
  public static void assertResultsContainsExactlyInAnyOrder( // 断言实际结果和预期结果包含完全相同的元素，不考虑顺序
      List<Result> actualResults, List<ExpectedResult> expectedResults) {
    expectedResults = new ArrayList<>(expectedResults); // 创建预期结果的副本，避免修改原始列表
    for (Result actualResult : actualResults) { // 遍历实际结果列表
      ExpectedResult matchedExpectedResult = findFirstMatchingResult(actualResult, expectedResults); // 在预期结果中查找匹配的预期结果
      if (matchedExpectedResult == null) { // 如果没有找到匹配的预期结果
        Assertions.fail("This actual result is not expected: " + actualResult); // 断言失败，报告未预期的实际结果
      } else {
        expectedResults.remove(matchedExpectedResult); // 找到匹配的预期结果，从预期结果列表中移除
      }
    }
    if (!expectedResults.isEmpty()) { // 检查预期结果列表是否为空
      Assertions.fail( // 如果不为空，说明实际结果缺少某些预期结果
          "The given expected results are missing from the actual results" + expectedResults); // 断言失败，报告缺少的预期结果
    }
  }

  /**
   * Asserts the actualResults are a subset of expectedResults. In other words, actualResults are
   * contained into expectedResults
   *
   * @param actualResults of list of results
   * @param expectedResults a list of expected results
   */
  public static void assertResultsAreASubsetOf( // 断言实际结果是预期结果的子集，即所有实际结果都能在预期结果中找到
      List<Result> actualResults, List<ExpectedResult> expectedResults) {
    expectedResults = new ArrayList<>(expectedResults); // 创建预期结果的副本，避免修改原始列表
    for (Result actualResult : actualResults) { // 遍历实际结果列表
      ExpectedResult matchedExpectedResult = findFirstMatchingResult(actualResult, expectedResults); // 在预期结果中查找匹配的预期结果
      if (matchedExpectedResult == null) { // 如果没有找到匹配的预期结果
        Assertions.fail("The actual result " + actualResult + " is not expected"); // 断言失败，报告未预期的实际结果
      } else {
        expectedResults.remove(matchedExpectedResult); // 找到匹配的预期结果，从预期结果列表中移除
      }
    }
  }

  /** Utility class used in testing to facilitate the comparison of {@link Result} */
  public static class ExpectedResult { // 预期结果类，用于测试中方便比较Result对象，忽略列的顺序
    private final ImmutableSet<Column<?>> columns; // 不可变的列集合，存储预期结果的所有列

    private ExpectedResult(ExpectedResultBuilder builder) { // 私有构造函数，通过Builder模式创建实例
      this.columns = ImmutableSet.copyOf(builder.columns); // 将Builder中的列列表复制为不可变集合
    }

    @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs对外部引用暴露的警告
    public Set<Column<?>> getColumns() { // 获取列集合
      return columns; // 返回不可变的列集合
    }

    /**
     * Verify the equality with a {@link Result} but ignores the columns ordering.
     *
     * @param other a Result
     * @return true if this object is equal to the other
     */
    public boolean equalsResult(Result other) { // 验证与另一个Result对象的相等性，忽略列的顺序
      if (columns.size() != other.getColumns().size()) { // 首先检查列数量是否相同
        return false; // 列数量不同，直接返回false
      }

      // Columns ordering is not taken into account
      for (Column<?> column : columns) { // 遍历所有列
        if (!column.equals(other.getColumns().get(column.getName()))) { // 按列名查找并比较列值是否相等
          return false; // 有任何列不相等，返回false
        }
      }

      return true; // 所有列都相等，返回true
    }

    @Override
    public String toString() { // 重写toString方法，返回对象的字符串表示
      return MoreObjects.toStringHelper(this).add("columns", columns).toString(); // 使用MoreObjects工具类生成包含列信息的字符串
    }

    public static class ExpectedResultBuilder { // ExpectedResult的Builder类，用于构建ExpectedResult对象
      private final List<Column<?>> columns = new ArrayList<>(); // 列列表，用于存储构建过程中的列

      public ExpectedResultBuilder column(Column<?> column) { // 添加单个列到Builder
        columns.add(column); // 将列添加到列列表
        return this; // 返回Builder对象，支持链式调用
      }

      public ExpectedResultBuilder columns(Collection<Column<?>> columns) { // 添加多个列到Builder
        this.columns.addAll(columns); // 将列集合中的所有列添加到列列表
        return this; // 返回Builder对象，支持链式调用
      }

      public ExpectedResult build() { // 构建ExpectedResult对象
        return new ExpectedResult(this); // 使用当前Builder创建ExpectedResult实例
      }
    }
  }
}
