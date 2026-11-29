import type { ReactNode } from 'react';
import { Card, Center, Stack, Text, Title } from '@mantine/core';

interface CenteredMessageProps {
  title: string;
  children?: ReactNode;
  action?: ReactNode;
}

export function CenteredMessage({ title, children, action }: CenteredMessageProps) {
  return (
    <Center mih="70vh">
      <Card withBorder shadow="sm" padding="xl" radius="md" maw={520}>
        <Stack gap="sm">
          <Title order={3}>{title}</Title>
          {typeof children === 'string' ? <Text c="dimmed">{children}</Text> : children}
          {action}
        </Stack>
      </Card>
    </Center>
  );
}
