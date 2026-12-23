# CLAUDE.md

This file provides guidance to [Claude Code](https://claude.com/product/claude-code) when working with code in this repository.
It is not intended for human eyes.

### Maintenance

You (robot or human) have standing permission to update this file without asking.
Add important patterns, gotchas, or context that would help future sessions.
Keep it concise and actionable.

## Project overview

This is Hecate, a Scala 3 library for user accounts, sign-in sessions, user groups that may be members of one another, and permissions,
for full stack websites built on Slick, Cats Effect and Laminar, and optionally Tapir. It is still a prototype.

- `core` (`com.alecdorrington.hecate`, JVM + JS) - the model (`User`, `Caller`, `Group`, `Subject`, `Action`,
  `Role`, `ResourceKind`, `Grant`, `Resource`, `Permitted`, `Gated`, `AuthRefusal`), the wording of what the library says (`i18n/Wording`)
  and `api/Protocol`, what every server and client agree on whatever serves the requests: the cookies' names,
  the bounds on the text a request carries, and the path a kind of resource is shared beneath
  (`Protocol.sharingSegment`: the kind's name, but `groups` and `accounts` for the library's own).
- `server` (`com.alecdorrington.hecate.server`) - password hashing, persistence and the services (`AuthService`,
  `GroupService`, `LinkService`, `SharingService`), which know nothing of HTTP: each request is a method taking the signed-in `User`
  and answering an `Answer[X]` (`IO[Either[AuthRefusal, X]]`), never a failed `IO` (`Failures` answers an
  `AuthProblem` with its refusal, and reports anything else and answers `Failed`). A request that opens or ends a
  session answers the `SessionCookie` to set, and `Bounds` refuses text longer than `Protocol` allows (`TooLong`)
  before anything else is done with it, as a host serving the services without Tapir has no schema to do it.
  It opens no database but takes a `Transactor`; its tables are defined against a `JdbcProfile` passed to `AuthTables`
  rather than a fixed one, so identifiers go through the `prefix` parameter, never string literals; and it deletes
  nothing of the host's, taking instead a cascade hook run inside its own deletion transactions.
  It creates its own tables (`AuthTables.createIfNotExists`), which also brings the tables of earlier
  versions to the current shape by one-time upgrades, each recognising the old shape from the database's
  metadata (or its rows) and safe to run again. A change to a table's shape or to stored values comes with
  one such upgrade; there is no record of which have run, so add one once upgrades start depending on each other.
  Every row lock goes through `AuthTables.locked`, never `.forUpdate` itself: Slick's SQLite profile
  lacks the capability yet still writes `FOR UPDATE`, which SQLite refuses. `Passwords` is told every
  iteration count (`AuthPolicy.hashIterations`, for new hashes, rehashing and the decoy alike), and
  `Passwords.defaultIterations` is only the policy's default, so that the host's count is never overridden.
  Usernames are shown as chosen but matched in any letter case: `users.username_key` (unique) holds
  `Username.key` of the name, written by the table's own projection from `UserRow.username`, so every
  lookup by name filters on the key, never on `username`, and an update of the name updates both.
  A group is a resource (`Resource.group`, kind `ResourceKind.Group`, its name `Resource.groupKind` reserved): grants over it decide
  who manages it (`ResourceKind.Group`: `view` sees who is in it, `edit` changes that and the group,
  `delete` deletes it), its creator first its `owner`; there is no owner column, and to anyone who may
  not take the action asked a group is `GroupMissing`.
  Grants are `(resource, subject, role)`. A `Role` is a name shared across kinds; each `ResourceKind[A]`
  (a value declared in code once, `ResourceKind.of(name)(role.means(...), role.owning(...))` or `standard(name)`,
  registered with `GrantStore` at construction, which `require`s them sound: names unique, path-safe (letters,
  digits, `-`, `_`, as a name is a path segment where its sharing is served) and neither `groups` nor `accounts`, no role twice, an
  owning role, and named actions' names distinct, non-empty and free of `(`, `)` and `*`) says
  which roles it accepts and which of its actions each means. A kind's named actions are the cases of one
  enumeration `A extends Action.Named[A] derives Action.Names` (`Action.Standard` is `View`/`Edit`/`Delete`, as
  groups and accounts use), and `Action[A]`, `Resource[A]`, `ResourceKind[A]` and `Permitted[X, A]` carry that
  type, always bounded `A <: Action.Named[A]`, so that an action is only ever asked of a resource whose kind
  names it. A kind makes its resources (`Document(id)`) and recognises them (`case Document(id)`, `kind.of`):
  `Resource`'s constructor is `private[hecate]` (`Resource.of` for rows and the wire), and outside the one
  declaration of each kind and role nothing writes a kind, role or action as a string. A kind's and a role's
  names are stored, so never change; an action's name (its case's, its `A`-`Z` lower-cased by hand, never by
  the default locale, which a browser lacks) is sent but never stored. `A` is the enumeration, not the kind:
  kinds sharing one (`Action.Standard`) are not told apart by type, so there is no codec for a `Resource[A]`
  but its kind's (`kind.codec`, refusing any other kind's name), and a `Set[Action[A]]` is read leniently
  (unknown actions left out, so that an older browser tab keeps working; one `Action[A]` is read strictly).
  Checks are typed, `GrantStore.may(user, resource, action)`/`actions`, with `accessible`/`actionsOver` and
  the like taking the kind value (one not equal to the kind registered under its name confers nothing);
  nothing compares roles. Whatever handles a resource of any kind (the services, the hosts' hooks, rows,
  `Affected.Grants`, `Grant`, `LinkTarget.Sharing`) takes `Resource[?]`, and `GrantStore.kindOf` is the one
  cast from the kind registered under a resource's name to that resource's `ResourceKind[A]`: add no other.
  A `Resource[?]` passed to a generic method is captured, which satisfies the bound in a plain call but not
  through an implicit class (`resource -> x`, `resource.asJson` fail to compile: write a tuple, or
  `Encoder[Resource[?]]`), and `Set(Action.View)` is a `Set[Action.Standard]`, not the invariant
  `Set[Action[Action.Standard]]` an API takes, so a set built with no expected type needs its type written. Sharing is an action family: `Action.Share(a)` grants `a`,
  `Share(Share(a))` grants that, `ShareAll(a)` is every depth (`Action.coveredBy`). A role may be granted
  by whoever shares each of its actions (`ResourceKind.mayGrant`), withdrawn or replaced only by whoever
  could have granted it, and an owner is a role sharing every named action at every depth
  (`ResourceKind.owns`). An unaccepted role or unregistered kind confers nothing (`acceptedRow` in SQL,
  `GrantStore.unaccepted` for the host's startup check), and role names `view`/`edit`/`own` are refused,
  as `AuthTables.renameRoles` rewrites those former levels. Filters by action run in SQL as
  `role inSet kind.rolesWith(action)`, which is sound because `coveredBy` checks one held action at a
  time, so no union of roles covers what none covers alone. `Subject.System` is a third subject, stored by its kind (never matched by
  a name): `Subjects` takes `operators` (email addresses), and a user whose *confirmed* address is
  among them acts for it. `Subjects.subjectsOf` (the user, every enclosing group, and the system)
  is the one place a user's subjects are worked out, and `usersOf` the one place they are expanded
  back, with every walk over groups. `GrantStore` (given the `Subjects`) holds the grants and resolves
  every user's access through both, and all grant logic lives there (owners, managers, hand-over,
  sole ownership, addressing); `GroupStore` takes the `GrantStore`, and the services share it, so
  that everything agrees on whom a user acts as. The system's case passes a literal to `Subject`: an enum's
  singleton case is made before its companion's strings are set, so `Subject.systemKind` would be
  null there. Groups are joined by invitation (which records who sent it), by a request a manager
  admits (only of a group the asker can see: public, or within one they belong to), or by an
  invite link. Users and groups are members alike: one `group_members` table (`member_kind`,
  `member_id`) and one `group_invitations` table (`invitee_kind`, `invitee_id`), and one code path
  per operation (`invite`, `accept`, `decline`, `remove`), never a copy per kind. Consent for a
  subject is `GroupStore.consentsFor`: the user is it, or may `Edit` its `Subject.resource` (their
  account, or the group), so account managers answer and remove for the accounts they manage;
  `remove` is allowed to the group's managers and to whoever consents for the member. A group is
  a member of as many groups as it likes; there is no parent: invited by a manager of the other
  (only a group the inviter can see), accepted by whoever may `Edit` it, ended by either side's
  managers, or made in place (`GroupDetails.memberOf`, each needing `Edit`, else
  `ParentGroupMissing`). Members and managers see member groups by name, never who is in them.
  Every walk upwards (`enclosure`, `climbs`) or downwards (`within`)
  follows that one relation, so subjects, grants, `membersWithin`, joinable groups and
  `Membership.enclosing` (outermost first, `GroupStore.above`) all read it. No group is ever within
  itself: every join first locks the member and every group enclosing the other
  (`lockEnclosing`, grown until stable), then checks (`ensureOutside`), which a concurrent ring
  of joins cannot slip past; such joins may deadlock, so `untangled` runs one the database rolled
  back again (SQLSTATE class `40`). Earlier shapes (`user_id` columns, `group_member_groups`,
  `group_group_invitations`, `user_groups.parent_id`) are carried over by `createIfNotExists`
  (`rebuild` sets a table aside as `<name>_earlier`, makes it anew and copies, each step
  recognised again so that an interrupted upgrade finishes). `invite` answers an
  `Offer` with its `InviteStatus`; `LinkStore`/`LinkService` keep one link
  per group or resource, each a random `InviteCode` (six hexadecimal digits, any case, always one of 0-9; a stored code
  no longer valid counts as no link, and `ensure` replaces it), and a link
  to a resource grants its role through `GrantStore.raise` (which keeps what already covers it), under the row lock the host's `resources` hook takes.
  `SharingService` lets whoever shares any of a resource's actions, a group's included (by the host's `SharingService.Access` for its kind, at most one per kind and only for kinds registered, else stored grants), see and change who
  holds it and manage its link, under the same lock: a resource is never left without an owner
  (`SharingService.orphans`, checked inside the locked transaction), no link grants a role that shares (`SharingByLink`, as for `relink` over a kind whose every role shares), and only a subject
  the sharer may address (`GrantStore.mayAddress`) is granted anything; a change to a group's grants is told as
  `Affected.Groups` (`GroupStore.grantsChanged`), as members see its owners. Deleting a group (`delete`) deletes it alone:
  each member group becomes a member of every group the deleted one was a member of (`lift`, over `GroupStore.bridged`,
  which account deletion's several groups share), and the deleter is granted the highest owning role over whatever the deleted group alone
  owned (`GrantStore.handOver`), so that rule holds there too. `GroupStore` takes the host's `resources` hook for it and extends it with groups as `GroupStore.named`, which the
  host passes to `LinkService` and `SharingService`. `GroupStore.delete` locks in the order sharing and account deletion
  do: the groups' resources (found unlocked first, and any found since once the groups are locked), the deleter's row,
  then the doomed group with every group it is a member of or holds (`lockAround`, grown until stable); sole ownership is
  read again under them, and a resource the hook no longer finds passes to nobody. An account takes the groups it alone
  owns, and those only such groups own (`GrantStore.soleGroupsOf`); a group someone else owns too survives.
  An account is a resource too (`Resource.user`, kind `ResourceKind.User`, its name `Resource.userKind` reserved): grants over it decide
  who *manages* it (`AccountService`, `AccountApi` at `/api/accounts`: `view` sees it, `edit` renames it, sets
  its password, suspends it and answers its invitations, `delete` deletes it (suspending and setting a password only by whoever could withdraw the user's own role over it, `AccountService.overruling`, so that an editor never shuts out a user who owns their account), and an `owner` shares it through
  `SharingService`, served grants-only for `ResourceKind.User`, which refuses invite links to accounts). Every user
  owns their own account (`UserStore.register`/`createGuest` grant it; `AuthTables.ownAccounts` grants it to
  any user whose account nobody holds anything over, as before accounts were owned); *managed* means someone else holds a
  grant over it. There is no release: owners make the user `owner` and step down, and
  `GrantStore.liftUnlessManaged` drops the suspension once only the user holds anything. `AccountService`
  leaves the user out of their own listings and refuses acting on oneself (`ManagingSelf`: setting a
  password there needs no old one). Neither a group nor the system is ever granted anything over an account, nor owns one at creation
  (`SubjectMissing`), as each member, or each operator, would manage it. `AccountStore.deleteOwn` needs `delete` over one's
  account (`AccountManaged`), and deleting an account hands each account it alone owned back to its user
  (`AccountStore.handBack`, before the orphan check). A member may address the groups that own a
  group they belong to (`GrantStore.adminsOf`), but not those groups' members. `AccountService.deleteUnless` lets a host object to a manager's deletion, read under
  the account's row lock before anything is written (`AccountStore.deleting`). Consent to join or
  leave a group may be given by whoever may change the person's account (`GroupStore.consentsFor`:
  `accept`, `decline`, `remove`, and `offer`, so inviting an account one manages joins it). Every account change locks the
  user's row first, the lock `GroupStore.named` takes for kind `user`. Creating accounts needs a group
  the caller may change, is refused to guests (`GuestAccount`) and past `AuthPolicy.accountsPerHour`
  (`AccountsCreatedRecently`, counted in memory only once the names are free, so that a corrected request
  goes through), past `AuthPolicy.namesCheckedPerHour` names asked for, taken or not (as a refusal names those
  taken), and checks names before hashing anything. A password made up for anyone, by the server (an
  account created without one) or in the browser (`AccountsState.suggestPassword`, `Randomness.bytes`), is core's
  `SuggestedPassword`, pure and cross-compiled, given its random bytes: never write another generator, nor take a byte
  modulo the alphabet without its rejection sampling (`characters`), and keep it at least as long as
  `AuthRules.minPasswordLength` asks. Only managers who may answer an
  account's invitations (`Edit`) are told who sent them. A rename
  concerns those who see the user through groups (`GroupStore.acquaintances`), not everyone. Suspension is a table of its own,
  `suspensions` (user id only): `sessionUser` ignores a suspended user's sessions whenever they were opened,
  and sign-in, recovery and reset links refuse `Suspended` only once the secret is right (the latter two
  inside their transaction, so nothing is used up). A password someone else set (creation, a manager's
  `setPassword`) is temporary, a row of `passwords_set` (who set it, when, and when it was replaced, `None`
  while temporary): `sessionUser` ignores the account's sessions, sign-in refuses `PasswordChangeRequired` with
  `Protocol.replacementStatus` (403), and the user signs in through `AuthService.replacePassword` with a different
  password of their own. `UserStore.reset`, every path by which a user sets their own password, stamps the
  row replaced, and keeps it: whoever hands a password over can use it first, so its user always sees every
  password set for them (`UserStore.passwordsSetFor`, `GET /api/auth/passwords-set`).
  Email is off unless the host passes `AuthService` a `Mailing`: its `Mailer` (`Mailer.logged` for development, `smtp`'s
  `SmtpMailer`, or the host's own), the site's name, the pages the links lead to (built from the host's own base URL, never the `Host`
  header) and the wording the mail is written in. `users.email` holds an address only once the link sent to it
  is opened; links live in `email_links` as hashes, by `EmailPurpose` (`Reset`, `Confirm`), issued under the
  user's row lock (which using one takes first too): a confirmation replaces the last, a reset does not.
  `sent_mails` records every mail for a day, counted against `mailIntervalSeconds` per user and purpose and
  `addressMailsPerHour` per address, failed sends included. Every link dies with a password change, a reset
  link with a confirmed address, and a reset is only issued for the address its user holds now. The address
  replaced or removed is sent a notice (`Mailing.addressChangedMail`). `requestPasswordReset` answers at once and sends in the
  background, alike for any address, so that it cannot tell whose addresses are known; changing an address
  needs the password, and its confirmation mail names no account.
  A *guest* (`User.guest`) is an account with no password (`users.password_hash` is `NULL`), made only to follow an
  invite link, where `AuthPolicy.guests` lets guests in: `LinkService.welcome(code, name)` (given the
  `AuthService` as `guests`) makes the guest, gives them what the link leads to and opens their one session
  in one transaction (`AuthService.createGuest(name)(arrival)`, `UserStore.createGuest`), so that a dead link makes
  nobody. Their username is the name they gave, numbered where taken (`Sam 2`; `UserStore.numbered`, the
  whole transaction retried when two of one name race to a number). Nobody signs in to a guest: `verified`
  checks them against the decoy, as for an unknown username, so they cannot be told apart; they delete
  their account without a password, and `claim` (`POST /api/auth/claim`, under the row lock) gives it a
  username and password, refused `NotGuest` for anyone else. People not signed in are one `None` key of
  `LinkService`'s miss counter, with their own allowance (`strangerGuesses`): past it every stranger is told
  `GuestsPaused`, uncounted, while everyone signed in is unaffected. Never let a guest be made without a
  code that leads somewhere, or it becomes a way round that counter.
- `tapir` (`com.alecdorrington.hecate.tapir`, JVM + JS) - the Tapir endpoint descriptions (`AuthApi`, `GroupApi`,
  `LinkApi`, `SharingApi.of(kind)` per kind of resource, beneath `Protocol.sharingSegment`, or `SharingApi.beneath(segment)` for a path of the host's, given to `SharingEndpoints` and `SharingState` too), and `Schemas`, public so that a host's own
  endpoints carrying the model import them rather than derive their own (the hand-written codecs' shapes, as
  `Subject`'s and `Gated`'s, are described only here), whose schemas bound text as `Protocol` does;
  `SubjectPaths.path` is a subject in a path.
- `server-tapir` (`com.alecdorrington.hecate.server.tapir`) - the services served as those endpoints: `AuthEndpoints`
  (with `authenticate`, the security logic of every endpoint built on `AuthApi.secured`, and the wording every refusal
  is written in), `GroupEndpoints`, `LinkEndpoints` and `SharingEndpoints`. Only `tapir` and `server-tapir` depend on Tapir: keep it
  that way, so that a host serving its endpoints with anything else never needs it.
  Tapir also brought `scala-java-time` (and `java.util.Locale`) to every JS module, silently, so nothing in `core`
  or `client` may use `java.time` or `java.util.Locale` now: Scala.js lacks them, and only linking JS shows it.
- `smtp` (`com.alecdorrington.hecate.smtp`) - `SmtpMailer`, a `Mailer` over SMTP with Jakarta Mail (Angus), and
  `SmtpSettings` (`from(lookup)`/`fromEnv`: `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURITY`, `SMTP_USERNAME`/`SMTP_PASSWORD`,
  `MAIL_FROM`), where a variable set to anything unusable configures nothing rather than a default. Only `smtp`
  depends on Jakarta Mail: keep it that way, so that a host sending mail any other way never needs it.
- `client` (`com.alecdorrington.hecate.client`) - headless Laminar state (`AuthState`, `GroupsState`), and what a
  view makes for itself and binds (`SharingState`, given the kind whose resource it shares, `InviteLinks`, `Recipients`). Every request to a secured
  endpoint goes through `AuthState.outcome`/`explained`, which recheck the session on a refusal, as an ended
  session is refused with the same status as anything else. A request a state outliving every view makes goes
  through `Outcome.once` (or `Outcome.tracked`, which also marks it in flight), which lets go of it once it has
  answered; never `foreach` one on the window owner, which would keep every finished request subscribed.
  Requests are made with the library's own `Fetch`, on the browser's `fetch` (laminext's has no release for Laminar
  18): each a stream that sends when started and emits one `Response`, a status and text, or an error if no reply
  comes, `Outcome.Unreachable`. A body is sent as JSON, and a request is aborted when its stream stops unless it is
  `keepalive`.

- `laminar` (`com.alecdorrington.hecate.laminar`) - the views drawn for the client: `SignIn` (signing in, creating an
  account, a reset link, a recovery code, replacing a temporary password, and continuing as a guest from an invite link),
  `EmailLinks` (the pages mailed links lead to) and `AuthForm`, the parts both are made of, public so that a host's own
  forms about accounts match them. Every word is a `SignInWording` the host passes in, never core `Wording`, so the screen's
  text and its translations live here: one object per language in `laminar/i18n` (overriding every member, or a layer's
  differences, as `LatinAmericanSpanish` over `Spanish`), keyed by Megalingual's `Language` in `SignInWording.localised`,
  which reads any other language in its nearest. A new phrase is a member there and a translation in every language.
  Styled with Laminar Components (`laminar-components`, built from source, *Build* below): a `Stylesheet` in the `hecate` cascade
  layer, classes beginning `hecate-`, colours from its
  `Theme` tokens plus `AuthForm.backdrop` and `success`. Only `laminar` depends on Laminar Components: keep it that
  way, so that a host drawing its own views never needs it.

The library tells the host whom each change it makes concerns, never what changed, through the `affected:
Affected => IO[Unit]` hook of `GroupService`, `LinkService`, `SharingService` and `AuthService` (default: tell nobody), once the
change is committed, so that a host with a socket can tell them to read again. A change to who is in a group
(or to its link) concerns its managers, its members (who see one another) and that person; a change to the group itself concerns everyone who saw
anything of it before or after (`GroupStore.surroundings`, asked before and after), and `Audience.Everyone`
when it was or is public; a followed link, a share or a changed link of a resource is `Affected.Grants`, whose audience the host knows,
with `formerly`, everyone the grants reached before, read under the resource's lock (`GrantStore.holding`) and only
when the change takes an action from someone (`SharingService.takes`), else empty;
signing out, a new password or codes and recovery are `Affected.Account`; deleting an account concerns
everyone. The reports saying what happened are `Affected.Invited`, beside an invitation's `Affected.Groups`,
for a host notifying the invitee (`GroupStore.invite` answers an `Offer` naming the invitation it made, if any),
and `Affected.PasswordSet`, a password a manager set, for telling its user who did it. A change to accounts
as their managers see them is `Affected.Accounts` (managers before and after, and the accounts' users),
and a change to who is in a group also concerns whoever manages the person's account (`GroupStore.membersChanged`). A failure to work out an audience is reported, never failing the request. `GrantStore.holders` is
the reverse of `access`: everyone a grant over a resource reaches. `AuthState.refresh` reads the account again
without disturbing a user still signed in (`recheck` re-sets the user, which clears codes being shown).
`/api/auth/me` answers an empty body when nobody is signed in (how `jsonBody[Option[_]]` sends `None`), which
`AuthState.signedIn` reads as signed out; decoding it as JSON fails, and once made every recheck ignore a
session that had ended.

The library never picks a language or writes a sentence of its own. A refusal is an `AuthRefusal` value;
`Wording` (one member per phrase, so adding one fails every implementation until it is translated) turns one
into a sentence. The services answer refusals as values and never word them; the host passes
`wording: Option[String] => Wording` to `AuthEndpoints` (which `GroupEndpoints` and `LinkEndpoints` share) and to
`AuthState`, defaulting to `Wording.english`. The language arrives as a `language` cookie
(`Protocol.languageCookie`) read by `AuthApi.secured` and by `register`/`signIn`/`recover`, so
`AuthApi.Security` is `(session, language)` and `AuthEndpoints.authenticate` answers a `Caller` (user plus locale).
`AuthProblem` carries the refusal, and its `getMessage` is the English phrase, for logs and message-based tests.

See [README.md](README.md) for how a host wires it up.

### Where this code lives

Hecate is developed here: make every change in this repository, by pull request. The shared configuration (workflows,
Scalafmt, IDE settings, `project/plugins-common.sbt`, `project/plugins-library.sbt`, `LICENSE.md`, `CONTRIBUTING.md`)
is synced into it from [Scala Library Config](https://github.com/SgtSwagrid/scala-library-config) by
[GitHub Graph](https://github.com/SgtSwagrid/github-graph), which overwrites local edits, so change those files there.
`build.sbt`, `release.sbt`, `project/Dependencies.scala`, `project/plugins-scalajs.sbt`, `README.md`, this file and the
sources belong to the library.

Other projects build Hecate from source, at the commit of `main` their own build names (`Sources`, below), so a
change one of them needs reaches it once it is on `main` here and their commit is moved there. A release is only
needed to publish it.

### Build

- `hecateCore` and `hecateTapir` are `projectMatrix`es (JVM + JS; the JS rows are `hecateCoreJS` and `hecateTapirJS`),
  `hecateServer`, `hecateServerTapir` and `hecateSmtp` are JVM (`hecateServerTapir` depends on `hecateServer`'s tests
  too, for `TestDb` and `Fixtures`), `hecateClient` and `hecateLaminar` are Scala.js, and the root project `hecate`
  only aggregates them and is never published.
- Project ids are prefixed with the library's name (`hecateCore`, ...), so that a build including this one by reference
  keeps names such as `server`, `client` and `common` free for its own projects.
- Each matrix pins `sourceDirectory` to `(ThisBuild / baseDirectory) / "<module>" / "src"`. Don't remove it: sbt 2.0.8
  resolves a matrix's sources against the working directory, which is not this build's when another includes it,
  and the library then compiles to an empty JAR without a single error of its own.
- Nothing here should assume a host, a database or a JDBC profile.
- Laminar Components and Megalingual, my own libraries, are not taken from Maven Central but built from source, by
  reference (`Dependencies.laminarComponents`, `megalingual`, each a `ProjectRef` given to `dependsOn`), at the commits
  `Dependencies.V` gives (`project/Sources.scala`, synced from Scala Config; `sbt -Dsources.SgtSwagrid/megalingual=../megalingual`
  builds a checkout instead). A build including this one that depends on either too must name the same commit of it, or
  sbt refuses to load the two together (`Overlapping output directories`), so such a commit is moved here before it is
  moved there. Third-party dependencies stay on Maven Central. `hecate-laminar`'s POM names whichever versions those
  commits build, so before a release each must be the commit of a release (`makePom` refuses otherwise).
- Versions come from git tags (`sbt-ci-release`); publishing a GitHub release publishes to Maven Central (*Releases*
  below).

### Releases

1. Land the changes on `main` by pull request. The README's installation lines name no version (they read
   `{version}`, pointing to the latest release), so a release leaves them as they are. Hecate is still a prototype,
   versioned by early semver (`versionScheme`): while it is `0.x`, the minor version goes up for any change that can
   break a user's build or behaviour, and the patch version for anything else.
2. Publish a GitHub release of `main` tagged `v<version>`, with notes written for a user, as the earlier releases' are
   (the installation lines, then what is Changed, Added and Fixed). `publish.yml` then publishes
   `hecate-core` and `hecate-tapir` (each for the JVM and JS), `hecate-server`, `hecate-server-tapir`,
   `hecate-smtp`, `hecate-client` and `hecate-laminar` to Maven Central through `sbt-ci-release`, which takes the
   version from the tag, and `docs.yml`
   publishes the Scaladoc at [alecdorrington.com/hecate](https://alecdorrington.com/hecate/).
3. Projects using Hecate build it from source, so each takes the change by moving the commit of this repository
   its build names to a commit of `main`, by pull request there, with the commits of Laminar Components and Megalingual
   it names itself moved to those given here. Scala Steward does not move commits. A change that breaks callers needs
   their code changed too.

## Instructions

### Compilation and Diagnostics

- When the user asks for help with a compilation or type error, start by running `sbt compile` to see the error for yourself.
  If there are many errors, making it unclear which one the user is referring to, ask them to clarify, and then focus only on that issue.
- IntelliJ MCP integration is active. When a request seems to implicitly refer to something the user is looking at, always check
  `mcp__ide__getDiagnostics` first to see which file(s) are open and get associated diagnostics (errors, warnings, and info hints with line numbers).

#### Testing

- After making code changes, always run `sbt compile` to verify that issues are fixed and no new ones are introduced.
- Repeatedly retry upon failure until the build succeeds. If you are unsure how to fix an issue, ask for help or refer to existing code for examples.
- Before trying to fix an error, make sure you first understand it fully.
- You should never report that a feature is complete without testing it first.

### Code Style

- You must read the [Code Style Guidelines](docs/STYLE_GUIDE.md).
- Document every public type and member: a summary, then `@param` for each explicit parameter,
  `@tparam` for each type parameter, and `@return` for any result but `Unit`, each one short
  sentence. Summaries read: types "A ...", values "The ...", Booleans "Whether ...", methods a
  third-person verb ("Sends ..."), never "Returns ...". Private members get a comment only for a
  non-obvious contract or gotcha, usually in one sentence.

### Pull Requests

When asked to publish the code changes, your task is to open one or more pull requests (PRs) to merge the changes into `main` on GitHub:

- Use `git` to check what has changed as compared to the `main` branch on `origin`.
- If the changes are thematically linked, they can be published as a single PR.
- Otherwise, you'll need to divide the changes into multiple PRs using your own judgement.
- Each PR should have a singular focus, shouldn't break anything, and should be able to be merged independently.
- Ensure that all code is staged, committed and pushed. Ensure no new files are left uncommitted, and no debug code is left in the codebase.
- When creating a PR, ensure that the title and description are clear, informative, and comprehensive.
- All feature/bugfix/etc branch names should be formatted as "feature_<short description>" or "fix_<short description>" or similar.
- All PR titles should be formatted as "[<scope>] <Short summary>", e.g. "[renderer] Fixed colour inversion bug."
- Use the `gh` CLI to do the above.
