package io.instanto.gwtrpc.serializer;

import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Serializers for the JDK types that GWT-RPC handles with custom field serializers. These are the
 * same wire representations GWT's own client uses.
 */
public final class BuiltinSerializers {

  private BuiltinSerializers() {}

  public static void registerAll(SerializationRegistry registry) {
    // Values
    registry.register(new StringSerializer());
    registry.register(new BooleanSerializer());
    registry.register(new ByteSerializer());
    registry.register(new CharacterSerializer());
    registry.register(new DoubleSerializer());
    registry.register(new FloatSerializer());
    registry.register(new IntegerSerializer());
    registry.register(new LongSerializer());
    registry.register(new ShortSerializer());
    registry.register(new DateSerializer());

    // Arrays
    registry.register(new BooleanArraySerializer());
    registry.register(new ByteArraySerializer());
    registry.register(new CharacterArraySerializer());
    registry.register(new DoubleArraySerializer());
    registry.register(new FloatArraySerializer());
    registry.register(new IntegerArraySerializer());
    registry.register(new LongArraySerializer());
    registry.register(new ShortArraySerializer());
    registry.register(new StringArraySerializer());
    registry.register(new ObjectArraySerializer());

    // Collections
    registry.register(new ArrayListSerializer());
    registry.register(new LinkedListSerializer());
    registry.register(new HashSetSerializer());
    registry.register(new LinkedHashSetSerializer());
    registry.register(new TreeSetSerializer());

    // Maps
    registry.register(new HashMapSerializer());
    registry.register(new LinkedHashMapSerializer());
    registry.register(new TreeMapSerializer());

    // Standard exceptions. GWT sends //EX values as a normal serialized object carrying only
    // Throwable.detailMessage; register the common JDK types so callers can decode them without
    // hand-registering a ThrowableSerializer for every server-declared exception.
    registerThrowable(registry, "java.lang.Throwable", Throwable::new, "2953622131");
    registerThrowable(registry, "java.lang.Exception", Exception::new, "1920171873");
    registerThrowable(registry, "java.lang.RuntimeException", RuntimeException::new, "515124647");
    registerThrowable(registry, "java.lang.Error", Error::new);
    registerThrowable(
        registry,
        "java.lang.IllegalArgumentException",
        IllegalArgumentException::new,
        "1755012560");
    registerThrowable(registry, "java.lang.IllegalStateException", IllegalStateException::new);
    registerThrowable(
        registry, "java.lang.UnsupportedOperationException", UnsupportedOperationException::new);
    registerThrowable(
        registry, "java.lang.NumberFormatException", NumberFormatException::new, "3305228476");
    registerThrowable(registry, "java.lang.NullPointerException", NullPointerException::new);
    registerThrowable(registry, "java.lang.ArithmeticException", ArithmeticException::new);
    registerThrowable(registry, "java.lang.ClassCastException", ClassCastException::new);
    registerThrowable(
        registry, "java.lang.IndexOutOfBoundsException", IndexOutOfBoundsException::new);
    registerThrowable(
        registry, "java.lang.ArrayIndexOutOfBoundsException", ArrayIndexOutOfBoundsException::new);
    registerThrowable(
        registry,
        "java.lang.StringIndexOutOfBoundsException",
        StringIndexOutOfBoundsException::new);
    registerThrowable(
        registry, "java.lang.NegativeArraySizeException", NegativeArraySizeException::new);
    registerThrowable(registry, "java.lang.ArrayStoreException", ArrayStoreException::new);
    registerThrowable(registry, "java.lang.SecurityException", SecurityException::new);
    registerThrowable(registry, "java.io.IOException", java.io.IOException::new);
    registerThrowable(
        registry,
        "java.io.UnsupportedEncodingException",
        java.io.UnsupportedEncodingException::new);
    registerThrowable(
        registry, "java.io.FileNotFoundException", java.io.FileNotFoundException::new);
    registerThrowable(registry, "java.lang.ClassNotFoundException", ClassNotFoundException::new);
    registerThrowable(registry, "java.lang.NoSuchMethodException", NoSuchMethodException::new);
    registerThrowable(registry, "java.lang.NoSuchFieldException", NoSuchFieldException::new);
    registerThrowable(registry, "java.lang.InstantiationException", InstantiationException::new);
    registerThrowable(registry, "java.lang.IllegalAccessException", IllegalAccessException::new);
    registerThrowable(registry, "java.lang.InterruptedException", InterruptedException::new);
    registerThrowable(
        registry, "java.util.NoSuchElementException", java.util.NoSuchElementException::new);
    registerThrowable(
        registry,
        "java.util.ConcurrentModificationException",
        java.util.ConcurrentModificationException::new);
    // Server failures
    registry.register(
        new ThrowableSerializer<>(
            io.instanto.gwtrpc.IncompatibleRemoteServiceException.TYPE_NAME,
            io.instanto.gwtrpc.IncompatibleRemoteServiceException::new,
            io.instanto.gwtrpc.IncompatibleRemoteServiceException.SIGNATURE));
  }

  private static <T extends Throwable> void registerThrowable(
      SerializationRegistry registry, String typeName, ThrowableSerializer.Factory<T> factory) {
    registry.register(new ThrowableSerializer<>(typeName, factory));
  }

  private static <T extends Throwable> void registerThrowable(
      SerializationRegistry registry,
      String typeName,
      ThrowableSerializer.Factory<T> factory,
      String signature) {
    registry.register(new ThrowableSerializer<>(typeName, factory, signature));
  }

  // ---------------------------------------------------------------------
  // Values
  // ---------------------------------------------------------------------

  public static final class StringSerializer implements TypeSerializer<String> {
    @Override
    public String typeName() {
      return "java.lang.String";
    }

    @Override
    public String instantiate(SerializationStreamReader reader) {
      return reader.readString();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, String instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, String instance) {
      writer.writeString(instance);
    }
  }

  public static final class BooleanSerializer implements TypeSerializer<Boolean> {
    @Override
    public String typeName() {
      return "java.lang.Boolean";
    }

    @Override
    public Boolean instantiate(SerializationStreamReader reader) {
      return reader.readBoolean();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Boolean instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Boolean instance) {
      writer.writeBoolean(instance);
    }
  }

  public static final class ByteSerializer implements TypeSerializer<Byte> {
    @Override
    public String typeName() {
      return "java.lang.Byte";
    }

    @Override
    public Byte instantiate(SerializationStreamReader reader) {
      return reader.readByte();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Byte instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Byte instance) {
      writer.writeByte(instance);
    }
  }

  public static final class CharacterSerializer implements TypeSerializer<Character> {
    @Override
    public String typeName() {
      return "java.lang.Character";
    }

    @Override
    public Character instantiate(SerializationStreamReader reader) {
      return reader.readChar();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Character instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Character instance) {
      writer.writeChar(instance);
    }
  }

  public static final class DoubleSerializer implements TypeSerializer<Double> {
    @Override
    public String typeName() {
      return "java.lang.Double";
    }

    @Override
    public Double instantiate(SerializationStreamReader reader) {
      return reader.readDouble();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Double instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Double instance) {
      writer.writeDouble(instance);
    }
  }

  public static final class FloatSerializer implements TypeSerializer<Float> {
    @Override
    public String typeName() {
      return "java.lang.Float";
    }

    @Override
    public Float instantiate(SerializationStreamReader reader) {
      return reader.readFloat();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Float instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Float instance) {
      writer.writeFloat(instance);
    }
  }

  public static final class IntegerSerializer implements TypeSerializer<Integer> {
    @Override
    public String typeName() {
      return "java.lang.Integer";
    }

    @Override
    public Integer instantiate(SerializationStreamReader reader) {
      return reader.readInt();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Integer instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Integer instance) {
      writer.writeInt(instance);
    }
  }

  public static final class LongSerializer implements TypeSerializer<Long> {
    @Override
    public String typeName() {
      return "java.lang.Long";
    }

    @Override
    public Long instantiate(SerializationStreamReader reader) {
      return reader.readLong();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Long instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Long instance) {
      writer.writeLong(instance);
    }
  }

  public static final class ShortSerializer implements TypeSerializer<Short> {
    @Override
    public String typeName() {
      return "java.lang.Short";
    }

    @Override
    public Short instantiate(SerializationStreamReader reader) {
      return reader.readShort();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Short instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, Short instance) {
      writer.writeShort(instance);
    }
  }

  public static final class DateSerializer implements TypeSerializer<java.util.Date> {
    @Override
    public String typeName() {
      return "java.util.Date";
    }

    @Override
    public java.util.Date instantiate(SerializationStreamReader reader) {
      return new java.util.Date(reader.readLong());
    }

    @Override
    public void deserialize(SerializationStreamReader reader, java.util.Date instance) {}

    @Override
    public void serialize(SerializationStreamWriter writer, java.util.Date instance) {
      writer.writeLong(instance.getTime());
    }
  }

  // ---------------------------------------------------------------------
  // Arrays
  // ---------------------------------------------------------------------

  public abstract static class ArraySerializer<T> implements TypeSerializer<T> {
    private final String typeName;

    protected ArraySerializer(String typeName) {
      this.typeName = typeName;
    }

    @Override
    public final String typeName() {
      return typeName;
    }

    protected final int readLength(SerializationStreamReader reader) {
      int length = reader.readInt();
      if (length < 0) {
        throw new SerializationException("Negative GWT-RPC array length " + length);
      }
      return length;
    }
  }

  public static final class BooleanArraySerializer extends ArraySerializer<boolean[]> {
    public BooleanArraySerializer() {
      super("[Z");
    }

    @Override
    public boolean[] instantiate(SerializationStreamReader reader) {
      return new boolean[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, boolean[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readBoolean();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, boolean[] instance) {
      writer.writeInt(instance.length);
      for (boolean value : instance) {
        writer.writeBoolean(value);
      }
    }
  }

  public static final class ByteArraySerializer extends ArraySerializer<byte[]> {
    public ByteArraySerializer() {
      super("[B");
    }

    @Override
    public byte[] instantiate(SerializationStreamReader reader) {
      return new byte[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, byte[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readByte();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, byte[] instance) {
      writer.writeInt(instance.length);
      for (byte value : instance) {
        writer.writeByte(value);
      }
    }
  }

  public static final class CharacterArraySerializer extends ArraySerializer<char[]> {
    public CharacterArraySerializer() {
      super("[C");
    }

    @Override
    public char[] instantiate(SerializationStreamReader reader) {
      return new char[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, char[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readChar();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, char[] instance) {
      writer.writeInt(instance.length);
      for (char value : instance) {
        writer.writeChar(value);
      }
    }
  }

  public static final class DoubleArraySerializer extends ArraySerializer<double[]> {
    public DoubleArraySerializer() {
      super("[D");
    }

    @Override
    public double[] instantiate(SerializationStreamReader reader) {
      return new double[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, double[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readDouble();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, double[] instance) {
      writer.writeInt(instance.length);
      for (double value : instance) {
        writer.writeDouble(value);
      }
    }
  }

  public static final class FloatArraySerializer extends ArraySerializer<float[]> {
    public FloatArraySerializer() {
      super("[F");
    }

    @Override
    public float[] instantiate(SerializationStreamReader reader) {
      return new float[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, float[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readFloat();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, float[] instance) {
      writer.writeInt(instance.length);
      for (float value : instance) {
        writer.writeFloat(value);
      }
    }
  }

  public static final class IntegerArraySerializer extends ArraySerializer<int[]> {
    public IntegerArraySerializer() {
      super("[I");
    }

    @Override
    public int[] instantiate(SerializationStreamReader reader) {
      return new int[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, int[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readInt();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, int[] instance) {
      writer.writeInt(instance.length);
      for (int value : instance) {
        writer.writeInt(value);
      }
    }
  }

  public static final class LongArraySerializer extends ArraySerializer<long[]> {
    public LongArraySerializer() {
      super("[J");
    }

    @Override
    public long[] instantiate(SerializationStreamReader reader) {
      return new long[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, long[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readLong();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, long[] instance) {
      writer.writeInt(instance.length);
      for (long value : instance) {
        writer.writeLong(value);
      }
    }
  }

  public static final class ShortArraySerializer extends ArraySerializer<short[]> {
    public ShortArraySerializer() {
      super("[S");
    }

    @Override
    public short[] instantiate(SerializationStreamReader reader) {
      return new short[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, short[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readShort();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, short[] instance) {
      writer.writeInt(instance.length);
      for (short value : instance) {
        writer.writeShort(value);
      }
    }
  }

  public static final class StringArraySerializer extends ArraySerializer<String[]> {
    public StringArraySerializer() {
      super("[Ljava.lang.String;");
    }

    @Override
    public String[] instantiate(SerializationStreamReader reader) {
      return new String[readLength(reader)];
    }

    @Override
    public void deserialize(SerializationStreamReader reader, String[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readString();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, String[] instance) {
      writer.writeInt(instance.length);
      for (String value : instance) {
        writer.writeString(value);
      }
    }
  }

  public static final class ObjectArraySerializer extends ArraySerializer<Object[]> {

    /** Creates an array of the correct runtime component type. */
    public interface ArrayFactory {
      Object newArray(int length);
    }

    private final ArrayFactory factory;
    private final String signature;

    public ObjectArraySerializer() {
      this("[Ljava.lang.Object;", Object[]::new);
    }

    public ObjectArraySerializer(String typeName, ArrayFactory factory) {
      this(typeName, factory, null);
    }

    /**
     * @param signature the GWT serialization signature, or {@code null}
     */
    public ObjectArraySerializer(String typeName, ArrayFactory factory, String signature) {
      super(typeName);
      this.factory = factory;
      this.signature = signature;
    }

    @Override
    public String serializationSignature() {
      return signature;
    }

    @Override
    public Object[] instantiate(SerializationStreamReader reader) {
      return (Object[]) factory.newArray(readLength(reader));
    }

    @Override
    public void deserialize(SerializationStreamReader reader, Object[] instance) {
      for (int i = 0; i < instance.length; i++) {
        instance[i] = reader.readObject();
      }
    }

    @Override
    public void serialize(SerializationStreamWriter writer, Object[] instance) {
      writer.writeInt(instance.length);
      for (Object value : instance) {
        writer.writeObject(value);
      }
    }
  }

  // ---------------------------------------------------------------------
  // Collections and maps
  // ---------------------------------------------------------------------

  private static void writeCollection(SerializationStreamWriter writer, Collection<?> collection) {
    writer.writeInt(collection.size());
    for (Object value : collection) {
      writer.writeObject(value);
    }
  }

  private static void readCollection(
      SerializationStreamReader reader, Collection<Object> collection) {
    int size = reader.readInt();
    if (size < 0) {
      throw new SerializationException("Negative GWT-RPC collection size " + size);
    }
    for (int i = 0; i < size; i++) {
      collection.add(reader.readObject());
    }
  }

  private static void writeMap(SerializationStreamWriter writer, Map<?, ?> map) {
    writer.writeInt(map.size());
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      writer.writeObject(entry.getKey());
      writer.writeObject(entry.getValue());
    }
  }

  private static void readMap(SerializationStreamReader reader, Map<Object, Object> map) {
    int size = reader.readInt();
    if (size < 0) {
      throw new SerializationException("Negative GWT-RPC map size " + size);
    }
    for (int i = 0; i < size; i++) {
      Object key = reader.readObject();
      Object value = reader.readObject();
      map.put(key, value);
    }
  }

  public static final class ArrayListSerializer implements TypeSerializer<ArrayList<Object>> {
    @Override
    public String typeName() {
      return "java.util.ArrayList";
    }

    @Override
    public ArrayList<Object> instantiate(SerializationStreamReader reader) {
      return new ArrayList<>();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, ArrayList<Object> instance) {
      readCollection(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, ArrayList<Object> instance) {
      writeCollection(writer, instance);
    }
  }

  public static final class LinkedListSerializer implements TypeSerializer<LinkedList<Object>> {
    @Override
    public String typeName() {
      return "java.util.LinkedList";
    }

    @Override
    public LinkedList<Object> instantiate(SerializationStreamReader reader) {
      return new LinkedList<>();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, LinkedList<Object> instance) {
      readCollection(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, LinkedList<Object> instance) {
      writeCollection(writer, instance);
    }
  }

  public static final class HashSetSerializer implements TypeSerializer<HashSet<Object>> {
    @Override
    public String typeName() {
      return "java.util.HashSet";
    }

    @Override
    public HashSet<Object> instantiate(SerializationStreamReader reader) {
      return new HashSet<>();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, HashSet<Object> instance) {
      readCollection(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, HashSet<Object> instance) {
      writeCollection(writer, instance);
    }
  }

  public static final class LinkedHashSetSerializer
      implements TypeSerializer<LinkedHashSet<Object>> {
    @Override
    public String typeName() {
      return "java.util.LinkedHashSet";
    }

    @Override
    public LinkedHashSet<Object> instantiate(SerializationStreamReader reader) {
      return new LinkedHashSet<>();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, LinkedHashSet<Object> instance) {
      readCollection(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, LinkedHashSet<Object> instance) {
      writeCollection(writer, instance);
    }
  }

  public static final class TreeSetSerializer implements TypeSerializer<TreeSet<Object>> {
    @Override
    public String typeName() {
      return "java.util.TreeSet";
    }

    @Override
    @SuppressWarnings("unchecked")
    public TreeSet<Object> instantiate(SerializationStreamReader reader) {
      java.util.Comparator<Object> comparator = (java.util.Comparator<Object>) reader.readObject();
      return new TreeSet<>(comparator);
    }

    @Override
    public void deserialize(SerializationStreamReader reader, TreeSet<Object> instance) {
      readCollection(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, TreeSet<Object> instance) {
      writer.writeObject(instance.comparator());
      writeCollection(writer, instance);
    }
  }

  public static final class HashMapSerializer implements TypeSerializer<HashMap<Object, Object>> {
    @Override
    public String typeName() {
      return "java.util.HashMap";
    }

    @Override
    public HashMap<Object, Object> instantiate(SerializationStreamReader reader) {
      return new HashMap<>();
    }

    @Override
    public void deserialize(SerializationStreamReader reader, HashMap<Object, Object> instance) {
      readMap(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, HashMap<Object, Object> instance) {
      writeMap(writer, instance);
    }
  }

  public static final class LinkedHashMapSerializer
      implements TypeSerializer<LinkedHashMap<Object, Object>> {
    @Override
    public String typeName() {
      return "java.util.LinkedHashMap";
    }

    @Override
    public LinkedHashMap<Object, Object> instantiate(SerializationStreamReader reader) {
      boolean accessOrder = reader.readBoolean();
      return new LinkedHashMap<>(16, 0.75f, accessOrder);
    }

    @Override
    public void deserialize(
        SerializationStreamReader reader, LinkedHashMap<Object, Object> instance) {
      readMap(reader, instance);
    }

    @Override
    public void serialize(
        SerializationStreamWriter writer, LinkedHashMap<Object, Object> instance) {
      writer.writeBoolean(isAccessOrdered(instance));
      writeMap(writer, instance);
    }

    /**
     * GWT writes the access-order flag first. LinkedHashMap does not expose it, so probe a clone
     * the same way GWT's own client serializer does.
     */
    @SuppressWarnings("unchecked")
    private static boolean isAccessOrdered(LinkedHashMap<Object, Object> map) {
      LinkedHashMap<Object, Object> probe = (LinkedHashMap<Object, Object>) map.clone();
      probe.clear();
      Object first = new Object();
      Object second = new Object();
      probe.put(first, first);
      probe.put(second, second);
      probe.get(first);
      return probe.keySet().iterator().next() == second;
    }
  }

  public static final class TreeMapSerializer implements TypeSerializer<TreeMap<Object, Object>> {
    @Override
    public String typeName() {
      return "java.util.TreeMap";
    }

    @Override
    @SuppressWarnings("unchecked")
    public TreeMap<Object, Object> instantiate(SerializationStreamReader reader) {
      java.util.Comparator<Object> comparator = (java.util.Comparator<Object>) reader.readObject();
      return new TreeMap<>(comparator);
    }

    @Override
    public void deserialize(SerializationStreamReader reader, TreeMap<Object, Object> instance) {
      readMap(reader, instance);
    }

    @Override
    public void serialize(SerializationStreamWriter writer, TreeMap<Object, Object> instance) {
      writer.writeObject(instance.comparator());
      writeMap(writer, instance);
    }
  }
}
