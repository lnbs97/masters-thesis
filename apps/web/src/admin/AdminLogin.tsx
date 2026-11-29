import { useState, type FormEvent } from 'react';
import { Button, PasswordInput, Stack, Text } from '@mantine/core';
import { useMutation } from '@tanstack/react-query';
import { verifyAdminSecret } from '../api/admin';
import { ApiError } from '../api/types';
import { CenteredMessage } from '../components/CenteredMessage';
import { ErrorNotice } from '../components/ErrorNotice';
import { setAdminSecret } from './adminSession';

// Checks the secret against a real admin endpoint before keeping it, so a wrong
// secret is reported here instead of as an empty page later.
export function AdminLogin() {
  const [secret, setSecret] = useState('');
  const login = useMutation({
    mutationFn: (value: string) => verifyAdminSecret(value),
    onSuccess: (_participants, value) => setAdminSecret(value),
  });

  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (secret) login.mutate(secret);
  };

  const rejected = login.error instanceof ApiError && login.error.status === 403;

  return (
    <CenteredMessage title="Admin-Zugang">
      <form onSubmit={submit}>
        <Stack gap="sm">
          <Text c="dimmed" size="sm">
            Geheimnis für den Admin-Bereich eingeben.
          </Text>
          <PasswordInput
            label="Admin-Secret"
            value={secret}
            onChange={(event) => setSecret(event.currentTarget.value)}
            autoFocus
          />
          {login.isError &&
            (rejected ? (
              <ErrorNotice error={new Error('Das Secret ist ungültig.')} title="Zugriff verweigert" />
            ) : (
              <ErrorNotice error={login.error} />
            ))}
          <Button type="submit" loading={login.isPending} disabled={!secret}>
            Anmelden
          </Button>
        </Stack>
      </form>
    </CenteredMessage>
  );
}
