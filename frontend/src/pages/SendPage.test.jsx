import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, expect, it, vi } from 'vitest';
import { api, ApiError } from '../api.js';
import SendPage from './SendPage.jsx';

vi.mock('../api.js', async (original) => ({ ...(await original()), api: vi.fn() }));

const RECIPIENT = { walletNumber: 'PL0000000002', displayName: 'Ravi I.' };
const TRANSFER = { reference: 'ref-1', amount: 250, toWallet: 'PL0000000002' };

beforeEach(() => api.mockReset());

async function fillAndCheck() {
  render(<MemoryRouter><SendPage /></MemoryRouter>);
  await userEvent.type(screen.getByLabelText('Wallet number'), 'pl0000000002');
  await userEvent.type(screen.getByLabelText('Amount in rupees'), '250');
  await userEvent.click(screen.getByRole('button', { name: 'Check details' }));
}

it('shows who will be paid before any money moves', async () => {
  api.mockResolvedValueOnce(RECIPIENT);
  await fillAndCheck();
  expect(await screen.findByRole('heading')).toHaveTextContent('Pay ₹250.00 to Ravi I.?');
  expect(api).toHaveBeenCalledTimes(1);
  expect(api).toHaveBeenCalledWith('/wallets/PL0000000002/recipient');
});

it('reuses the same idempotency key when a payment is retried', async () => {
  api.mockResolvedValueOnce(RECIPIENT).mockRejectedValueOnce(new ApiError(0)).mockResolvedValueOnce(TRANSFER);
  await fillAndCheck();
  await userEvent.click(await screen.findByTestId('confirm'));
  expect(await screen.findByRole('alert')).toHaveTextContent('could not be reached');
  await userEvent.click(screen.getByTestId('confirm'));

  expect(await screen.findByTestId('reference')).toHaveTextContent('ref-1');
  const keys = api.mock.calls.slice(1).map(([, options]) => options.headers['Idempotency-Key']);
  expect(keys).toHaveLength(2);
  expect(keys[0]).toBe(keys[1]);
});

it('returns to the form and marks the field when the server rejects a value', async () => {
  api.mockResolvedValueOnce(RECIPIENT).mockRejectedValueOnce(new ApiError(400, {
    code: 'VALIDATION_FAILED', detail: 'Some fields are invalid.', errors: { amount: 'Enter at most 100000.00.' },
  }));
  await fillAndCheck();
  await userEvent.click(await screen.findByTestId('confirm'));
  expect(await screen.findByLabelText('Amount in rupees')).toHaveAccessibleDescription('Enter at most 100000.00.');
});
