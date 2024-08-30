
A [`TypeCodec`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/TypeCodec.html)
tells Cassandra how to encode, or decode, a particular JVM type.

Helenus tries to make their use as transparent and seamless as possible. Most `TypeCodec`s
are defined implicitly, so we don't have to worry about them in most cases.

Keep in mind that a `TypeCodec` is different from a `RowMapper`. The former tells Cassandra
how to map a single column to a JVM type. Whereas the latter tells Helenus how to map a _row_
into a Scala type, such as a tuple or a case class.


## When do we have to define our own TypeCodec?

Helenus provides `TypeCodec`s for the most common JVM types, such as `String`, `Int`,
`Boolean` and so on. It also provides instances for collections and tuples (we
can treat Scala Tuple as Cassandra Tuples).

We have to define a `TypeCodec` when using:

- An Enumeration
- A Case Class
- A Collection type that isn't supported out of the box

When a `TypeCodec` is required but no implicit instance is defined (or found), the compiler
will complain with an _implicit instance not found_ error.


## Enumerations

[Enumerations](https://www.scala-lang.org/api/2.13.x/scala/Enumeration.html) can be encoded
either by name, or by order, mapping the enumeration to a column of type `TEXT`, or `INT`
respectively.

By using `NominalEnumCodec` or `OrdinalEnumCodec` we can derive the `TypeCodec`:

```scala
import net.nmoncho.helenus.internal.codec.enums.{ NominalEnumCodec, OrdinalEnumCodec }

enum Fingers derives NominalEnumCodec:
    case Thumb, Index, Middle, Ring, Little

enum Planets derives OrdinalEnumCodec:
  case Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, Neptune


val fingerCodec: Codec[Fingers] = summon[Codec[Fingers]]
// fingerCodec: Codec[Fingers] = NominalEnumCodec[class repl.MdocSession$MdocApp$Fingers]
val planetCodec: Codec[Planets] = summon[Codec[Planets]]
// planetCodec: Codec[Planets] = OrdinalEnumCodec[class repl.MdocSession$MdocApp$Planets]
```

### Enumerations without extending `Enumeration`

We can use a `sealed trait` or a `sealed abstract class` as an idiom to define enumerations.
We can define a `TypeCodec` for them with a [`MappingCodec`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/MappingCodec.html):

```scala
sealed abstract class Room(val name: String)
object Room {
    case object LivingRoom extends Room("living-room")
    case object Bathroom extends Room("bathroom")
    case object Bedroom extends Room("bedroom")

    def apply(str: String): Room = str match {
        case "living-room" => LivingRoom
        case "bathroom" => Bathroom
        case "bedroom" => Bedroom
    }

    implicit val roomCodec: TypeCodec[Room] =
        Codec.mappingCodec[String, Room](Room.apply, _.name)
}
```

## User Defined Types (UDTs)
Cassandra [UDTs](https://docs.datastax.com/en/cql-oss/3.3/cql/cql_reference/cqlRefUDType.html)
can be mapped to _case classes_.

By using `UDTCodec` we can derive the `TypeCodec` for the case class:

```scala
import net.nmoncho.helenus.api.`type`.codec.UDTCodec

case class Address(street: String, number: Int, addition: String) derives UDTCodec
```

If you need more control over the `keyspace`, `name`, and `frozen` parameter of 
the UDT, there is an alternative method named `derive` that takes three optional
parameters:

- `keyspace`: In which keyspace is the CQL type defined. If left blank,
  the session's keyspace will be used.
- `name`: CQL Type's Name. If left blank, the `case class`
  `SimpleClassName` will be used (considering the column naming scheme)
- `frozen`: Where the CQL type is frozen or not. This is `true` by
  default.


```scala
UDTCodec.derive[Address](keyspace = "some_keyspace", name = "addr")
// res1: UDTCodec[Address] = repl.MdocSession$MdocApp$$anon$8@34ad5f11
```

### UDT Field Order

The field order that was used when declaring a UDT Type is important. For example,
consider the CQL `address` type:

```cql
CREATE TYPE address(
    street      TEXT,
    number      INT,
    addition    TEXT
);
```

If fields between the CQL Type and the case class align, then encoding will be
slightly more efficient. Helenus selects the most efficient encoding possible.


## Collections
We implement codecs for collection types to avoid conversions to and from Java Collections
(e.g like the conversions available in `scala.jdk.CollectionConverters`)


### Where is the `TypeCodec` for Collection _X_?
We don't provide `TypeCodec`s for all collections, just for some traits and some implementations.
If you need support for another collection, you can extend one of the three abstract classes:
`AbstractSeqCodec`, `AbstractSetCodec`, or `AbstractMapCodec`.

For example, say you'd like to add support for `ArraySeq`, you could implement it by doing:

```scala
import com.datastax.oss.driver.api.core.`type`.reflect.GenericType
import com.datastax.oss.driver.api.core.`type`.reflect.GenericTypeParameter
import com.datastax.oss.driver.shaded.guava.common.reflect.ScalaTypeToken
import com.datastax.oss.driver.shaded.guava.common.reflect.TypeParameter

class IndexedSeqCodec[T](inner: TypeCodec[T], frozen: Boolean)
    extends AbstractSeqCodec[T, IndexedSeq](inner, frozen) {

    override val getJavaType: GenericType[IndexedSeq[T]] =
        GenericType
            .of(new ScalaTypeToken[IndexedSeq[T]] {}
                .where(new TypeParameter[T] {}, inner.getJavaType().getType())
                .getType())
            .asInstanceOf[GenericType[IndexedSeq[T]]]

    override def toString: String = s"IndexedSeqCodec[${inner.getCqlType.toString}]"
}

implicit def indexedSeqOf[T](implicit inner: TypeCodec[T]): TypeCodec[IndexedSeq[T]] =
    new IndexedSeqCodec(inner, frozen = true)
```

Please remember to create an implicit instance so Helenus can pick up on it.

### And What About _Mutable_ Collections?

Just like immutable collections, Helenus provides `TypeCodec`s for some implementations,
like `Buffer`, or `mutable.IndexedSeq`. If you need support for another collection, you
can implement one yourself, it's pretty easy and straightforward.

Let's take `Buffer` as an example:

```scala
import scala.collection.mutable

class BufferCodec[T](inner: TypeCodec[T], frozen: Boolean)
    extends AbstractSeqCodec[T, mutable.Buffer](inner, frozen) {

    override val getJavaType: GenericType[mutable.Buffer[T]] =
        GenericType
            .of(new ScalaTypeToken[mutable.Buffer[T]] {}
                .where(new TypeParameter[T] {}, inner.getJavaType().getType())
                .getType())
            .asInstanceOf[GenericType[mutable.Buffer[T]]]

}
```

1. Create a class for the collection you want a `TypeCodec` for. This 
   class must take as parameter:
   1. The `TypeCodec` of its elements
   2. Whether this codec is used on a Frozen Collection
2. Extend one of the Collection `TypeCodec`. In this case we're using
   `AbstractSeqCodec`. Notice we have use `T` (ie. the collection element
   type), and `mutablecoll.Buffer` as type parameters. This will let the parent
   class know what's the expected collection type.
3. Override `getJavaType`, which should return a `GenericType` of the expected
   collection type, in this case `Buffer[T]`. A `GenericType` can be created as
   follows
   1. Use the `GenericType.of` method, while supplying a `TypeToken` of the
      expected collection type.
   2. Use the `where` method to specify any type parameters the collection will
      use. `Buffer` in this case only uses one type parameter, whereas `Map` would
      call `where` twice, one for the key type parameter and another for the value.
