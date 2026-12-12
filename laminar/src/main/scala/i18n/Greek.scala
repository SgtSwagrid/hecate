package com.alecdorrington.hecate
package laminar
package i18n

/** The sign-in screen's words in Greek. */
object Greek extends SignInWording:

  override val signInNote: String = "Συνδεθείτε για να συνεχίσετε."

  override val createAccountNote: String =
    "Δημιουργήστε λογαριασμό για να ξεκινήσετε."

  override val useRecoveryCodeNote: String =
    "Χρησιμοποιήστε έναν από τους κωδικούς ανάκτησης για να ορίσετε νέο συνθηματικό."

  override val forgotPasswordNote: String =
    "Εισαγάγετε τη διεύθυνση email του λογαριασμού σας και θα σας στείλουμε έναν σύνδεσμο για να ορίσετε νέο συνθηματικό."

  override val choosePasswordNote: String =
    "Το συνθηματικό σας το όρισε κάποιος άλλος. Επιλέξτε ένα δικό σας, διαφορετικό από αυτό, για να συνδεθείτε."

  override val invitedNote: String =
    "Έχετε προσκληθεί. Συνδεθείτε ή συνεχίστε ως επισκέπτης χωρίς λογαριασμό."

  override val guestNote: String =
    "Συνεχίστε χωρίς λογαριασμό. Όποιος σας προσκάλεσε θα βλέπει το όνομα που θα εισαγάγετε."

  override val chooseNewPasswordNote: String =
    "Ορίστε νέο συνθηματικό για τον λογαριασμό σας."

  override val confirmingEmailNote: String =
    "Επιβεβαίωση της διεύθυνσης email σας…"

  override val confirmAddressNote: String =
    "Επιβεβαιώστε αυτή τη διεύθυνση email μόνο αν ζητήσατε να τη χρησιμοποιήσετε για τον λογαριασμό σας."

  override val usernameLabel: String = "Όνομα χρήστη"

  override val recoveryCodeLabel: String = "Κωδικός ανάκτησης"

  override val passwordLabel: String = "Συνθηματικό"

  override val newPasswordLabel: String = "Νέο συνθηματικό"

  override val emailLabel: String = "Διεύθυνση email"

  override val yourNameLabel: String = "Το όνομά σας"

  override val capsLockOn: String = "Τα κεφαλαία (Caps Lock) είναι ενεργά."

  override val workingButton: String = "Επεξεργασία…"

  override val signInButton: String = "Σύνδεση"

  override val createAccountButton: String = "Δημιουργία λογαριασμού"

  override val resetPasswordButton: String = "Επαναφορά συνθηματικού"

  override val choosePasswordButton: String = "Επιλογή και σύνδεση"

  override val needAccountButton: String = "Χρειάζομαι λογαριασμό"

  override val forgotPasswordButton: String = "Ξεχάσατε το συνθηματικό;"

  override val backToSignInButton: String = "Πίσω στη σύνδεση"

  override val sendResetLinkButton: String = "Αποστολή συνδέσμου"

  override val useRecoveryCodeButton: String =
    "Χρήση κωδικού ανάκτησης εναλλακτικά"

  override val useEmailButton: String = "Χρήση διεύθυνσης email εναλλακτικά"

  override val continueButton: String = "Συνέχεια"

  override val continueAsGuestButton: String = "Συνέχεια ως επισκέπτης"

  override val confirmAddressButton: String = "Επιβεβαίωση διεύθυνσης email"

  override def atLeastCharacters(count: Int): String =
    s"Τουλάχιστον $count χαρακτήρες."
