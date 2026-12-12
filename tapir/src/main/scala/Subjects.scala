package com.alecdorrington.hecate
package tapir

import com.alecdorrington.hecate.model.Subject
import sttp.tapir.*

/** How a subject appears in a path, as in `person/7`, `group/7` or `system/0`. */
object Subjects:

  /**
    * The path segments naming a subject.
    *
    * @return
    *   An input reading a subject from its kind and identifier.
    */
  def path: EndpointInput[Subject] =
    (sttp.tapir.path[String]("kind") / sttp.tapir.path[Long]("id")).map(
      Mapping.fromDecode[(String, Long), Subject]((kind, id) =>
        Subject
          .of(kind, id)
          .fold(DecodeResult.Mismatch("person, group or system", kind))(
            DecodeResult.Value(_),
          ),
      )(subject => (subject.kind, subject.id)),
    )
