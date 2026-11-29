import { Alert } from '@mantine/core';
import { errorMessage } from '../api/types';

export function ErrorNotice({ error, title = 'Fehler' }: { error: unknown; title?: string }) {
  return (
    <Alert color="red" title={title} variant="light">
      {errorMessage(error)}
    </Alert>
  );
}
