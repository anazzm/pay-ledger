const TIME_ZONE = 'Asia/Kolkata';
const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const amount = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2 });
const date = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric', timeZone: TIME_ZONE });
const time = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit', timeZone: TIME_ZONE });

export const formatRupees = (value) => rupees.format(value);
/** For table columns, where the header already says what the number is. */
export const formatAmount = (value) => amount.format(value);
export const formatDate = (iso) => date.format(new Date(iso));
export const formatTime = (iso) => time.format(new Date(iso));

const TRANSFER_TYPES = { PAYMENT: 'Payment', DEPOSIT: 'Deposit', REVERSAL: 'Reversal' };
export const transferType = (type) => TRANSFER_TYPES[type];

const ACTIONS = {
  DEPOSIT: 'Deposited money',
  REVERSE_TRANSFER: 'Reversed a transfer',
  FREEZE_WALLET: 'Froze a wallet',
  UNFREEZE_WALLET: 'Unfroze a wallet',
  CHANGE_ROLE: 'Changed a role',
};
export const auditAction = (action) => ACTIONS[action];
