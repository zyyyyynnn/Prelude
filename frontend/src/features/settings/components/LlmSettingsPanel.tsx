import { useAuth } from '@/features/auth'
import { useQuery } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { fetchLlmConfig, fetchProviders } from '../api'
import { sectionTitles } from '../settings-context'
import { llmQueryKeys } from '../query-keys'
import { savedKeyMatchesScope } from '../llm-draft'
import { REASONING_LABELS, type LlmConfigResponse, type LlmProviderResponse } from '../types'
import { useLlmSettings } from '../use-llm-settings'
import {
  RiCloseLine,
  RiDeleteBinLine,
  RiEyeLine,
  RiEyeOffLine,
  RiRefreshLine,
} from '@remixicon/react'
import {
  Button,
  ErrorState,
  Field,
  FieldAction,
  FieldActions,
  Icon,
  Input,
  LoadingState,
  Panel,
  Select,
  SubSection,
} from '@/shared/ui'

const SAVED_KEY_CLEAR_HINT = '保存后清除已保存的 Key'

export function LlmSettingsPanel({ providerKey }: { providerKey?: string }) {
  const { accountId } = useAuth()
  const config = useQuery({
    queryKey: llmQueryKeys.config(accountId ?? 0),
    queryFn: fetchLlmConfig,
    enabled: accountId != null,
  })
  const providers = useQuery({ queryKey: llmQueryKeys.providers(), queryFn: fetchProviders })
  if (config.isPending || providers.isPending) return <LoadingState message="正在读取模型配置…" />
  const error = config.error || providers.error
  if (error || !config.data || !providers.data)
    return (
      <ErrorState
        message={error?.message ?? '模型配置不可用'}
        onRetry={() => {
          void config.refetch()
          void providers.refetch()
        }}
      />
    )
  return (
    <LlmSettingsForm
      key={`${accountId}:${providerKey ?? config.data.provider}:${config.data.customEndpointUrl}:${config.data.model}`}
      accountId={accountId ?? 0}
      config={config.data}
      providers={providers.data}
    />
  )
}

function LlmSettingsForm({
  accountId,
  config,
  providers,
}: {
  accountId: number
  config: LlmConfigResponse
  providers: LlmProviderResponse[]
}) {
  const state = useLlmSettings(accountId, config, providers)
  const endpointHint = state.protocol
    ? `填写接口根地址，系统会请求 ${state.protocol.endpointSuffix}。`
    : '内置接入方式使用系统配置的服务地址。'
  const revealKey = (
    <FieldAction
      label={state.showKey ? '隐藏 API Key' : '显示 API Key'}
      icon={state.showKey ? <Icon as={RiEyeLine} /> : <Icon as={RiEyeOffLine} />}
      onClick={() => state.setShowKey(!state.showKey)}
    />
  )
  const savedKeyInScope = savedKeyMatchesScope(config, state.draft)
  const keyHint =
    savedKeyInScope && config.apiKeyMasked
      ? state.clearingKey
        ? SAVED_KEY_CLEAR_HINT
        : `已保存 ${config.apiKeyMasked}`
      : config.hasApiKey
        ? state.custom
          ? '当前接入方式或地址已变更，保存需重新提供 Key'
          : '已保存的 Key 不适用于当前接入方式'
        : undefined
  const keyPlaceholder = state.clearingKey
    ? SAVED_KEY_CLEAR_HINT
    : savedKeyInScope || !state.custom
      ? '留空表示保留当前 Key'
      : '自定义接入方式必须配置 API Key'
  const clearAction = state.clearingKey ? (
    <FieldAction
      label="取消清除 Key"
      icon={<Icon as={RiCloseLine} />}
      onClick={state.cancelKeyClear}
    />
  ) : (
    <FieldAction
      label="清除已保存的 API Key"
      icon={<Icon as={RiDeleteBinLine} />}
      onClick={state.clearKey}
    />
  )
  const keyActions: [ReactNode, ReactNode] | [ReactNode] =
    savedKeyInScope && !state.custom ? [clearAction, revealKey] : [revealKey]
  return (
    <Panel
      title={sectionTitles.llm}
      actions={
        <Button loading={state.saving} onClick={state.save}>
          保存设置
        </Button>
      }
    >
      <div className="form-grid gap-md" data-slot="model-selection">
        <Field label="接入方式" htmlFor="llm-provider">
          <Select
            id="llm-provider"
            value={state.draft.provider}
            options={providers.map((provider) => ({
              value: provider.providerKey,
              label: provider.displayName,
            }))}
            onValueChange={state.selectProvider}
          />
        </Field>
        <Field label="模型" htmlFor="llm-model">
          {state.models.length ? (
            <Select
              id="llm-model"
              value={state.draft.model}
              options={[...new Set([state.draft.model, ...state.models.map((item) => item.model)])]
                .filter(Boolean)
                .map((model) => ({ value: model, label: model }))}
              onValueChange={state.selectModel}
            />
          ) : (
            <Input
              id="llm-model"
              value={state.draft.model}
              placeholder="输入模型 ID"
              onChange={(event) => state.update('model', event.target.value)}
            />
          )}
        </Field>
      </div>
      {state.custom && (
        <Field label="Base URL" htmlFor="llm-base-url" hint={endpointHint}>
          <div className="label-end-grid gap-sm">
            <Input
              id="llm-base-url"
              value={state.draft.customEndpointUrl ?? ''}
              placeholder={state.protocol?.placeholder}
              onChange={(event) => state.update('customEndpointUrl', event.target.value)}
            />
            {state.protocol?.modelDiscovery && (
              <Button
                type="button"
                variant="secondary"
                loading={state.discovering}
                onClick={state.discover}
              >
                <Icon as={RiRefreshLine} />
                检测模型
              </Button>
            )}
          </div>
        </Field>
      )}
      <Field label="API Key" htmlFor="llm-api-key" hint={keyHint}>
        <FieldActions actions={keyActions}>
          <Input
            id="llm-api-key"
            type={state.showKey ? 'text' : 'password'}
            autoComplete="off"
            value={state.draft.apiKey ?? ''}
            placeholder={keyPlaceholder}
            onChange={(event) => state.update('apiKey', event.target.value)}
          />
        </FieldActions>
      </Field>
      <SubSection title="高级设置">
        <div className="form-grid gap-md">
          {state.selectedCapability &&
          (state.custom ||
            state.selectedCapability.reasoning ||
            !state.selectedCapability.supportedReasoningLevels.includes(
              state.draft.reasoningLevel ?? 'AUTO',
            )) ? (
            <Field label="思考深度" htmlFor="llm-reasoning-level">
              <Select
                id="llm-reasoning-level"
                value={state.draft.reasoningLevel ?? ''}
                options={state.reasoningLevels.map((level) => ({
                  value: level,
                  label: REASONING_LABELS[level],
                }))}
                onValueChange={(value) => state.update('reasoningLevel', value as never)}
              />
            </Field>
          ) : null}
          <Field label="最大回复长度" htmlFor="llm-max-output-tokens">
            <Select
              id="llm-max-output-tokens"
              value={String(state.draft.maxOutputTokens ?? 4096)}
              options={[
                { value: '4096', label: '常规 · 4,096 tokens' },
                { value: '8192', label: '长回复 · 8,192 tokens' },
                { value: '32768', label: '深度分析 · 32,768 tokens' },
              ]}
              onValueChange={(value) => state.update('maxOutputTokens', Number(value))}
            />
          </Field>
        </div>
      </SubSection>
    </Panel>
  )
}
